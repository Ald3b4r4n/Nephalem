/**
 * @file nephalem/cheat_panel.cpp
 *
 * Nephalem: in-game cheat panel.
 *
 * Tabs:
 *  - Itens:   every base item, magic variant and unique item known by the game.
 *  - Jogador: infinite life/mana, gold, level, attributes, spells, map.
 *  - Warp:    every dungeon level and quest level, plus town spots (fountain, Wirt, Adria).
 *  - Quests:  grant (or restart), complete and reset every quest.
 */
#include "nephalem/cheat_panel.hpp"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <optional>
#include <random>
#include <string>
#include <string_view>
#include <utility>
#include <vector>

#include "automap.h"
#include "control/control.hpp"
#include "diablo.h"
#include "diablo_msg.hpp"
#include "engine/backbuffer_state.hpp"
#include "engine/palette.h"
#include "engine/path.h"
#include "engine/random.hpp"
#include "engine/rectangle.hpp"
#include "engine/render/primitive_render.hpp"
#include "engine/render/text_render.hpp"
#include "game_mode.hpp"
#include "inv.h"
#include "items.h"
#include "levels/dun_tile_data.hpp"
#include "levels/gendung.h"
#include "levels/setmaps.h"
#include "msg.h"
#include "multi.h"
#include "options.h"
#include "player.h"
#include "portal.h"
#include "qol/itemlabels.h"
#include "quests.h"
#include "spells.h"
#include "tables/itemdat.h"
#include "tables/townerdat.hpp"
#include "towners.h"
#include "tables/questdat.hpp"
#include "utils/display.h"
#include "utils/is_of.hpp"
#include "utils/language.h"
#include "utils/sdl_compat.h"
#include "utils/str_case.hpp"
#include "utils/str_cat.hpp"
#include "utils/ui_fwd.h"

namespace devilution {

// Defined in player.cpp (declared there only for debug builds).
void NextPlrLevel(Player &player);

namespace nephalem {

namespace {

enum class Tab : uint8_t {
	Items,
	Player,
	Warp,
	Quests,
};

constexpr int TabCount = 4;

enum class ItemCategory : uint8_t {
	All,
	Weapons,
	Armor,
	Jewelry,
	Consumables,
	Uniques,
	Quest,
	Count,
};

// Panel texts follow the game language: Portuguese, Spanish or English (default).
enum class PanelLanguage : uint8_t {
	En,
	Pt,
	Es,
};

PanelLanguage CurrentPanelLanguage()
{
	const std::string_view code = GetLanguageCode();
	if (code.substr(0, 2) == "pt")
		return PanelLanguage::Pt;
	if (code.substr(0, 2) == "es")
		return PanelLanguage::Es;
	return PanelLanguage::En;
}

std::string_view Tr(std::string_view pt, std::string_view en, std::string_view es)
{
	switch (CurrentPanelLanguage()) {
	case PanelLanguage::Pt:
		return pt;
	case PanelLanguage::Es:
		return es;
	default:
		return en;
	}
}

std::string_view CategoryLabel(int category)
{
	switch (category) {
	case 0:
		return Tr("Todos", "All", "Todos");
	case 1:
		return Tr("Armas", "Weapons", "Armas");
	case 2:
		return Tr("Armaduras", "Armor", "Armaduras");
	case 3:
		return Tr("Joias", "Jewelry", "Joyas");
	case 4:
		return Tr("Consum\xc3\xadveis", "Consumables", "Consumibles");
	case 5:
		return Tr("\xc3\x9anicos", "Uniques", "\xc3\x9anicos");
	default:
		return Tr("Itens de miss\xc3\xa3o", "Quest items", "Objetos de misi\xc3\xb3n");
	}
}

struct ItemEntry {
	std::string name;
	std::string search;
	ItemCategory category;
	bool unique;
	int index;
};

struct Button {
	Rectangle rect;
	int id;
};

bool PanelOpen = false;
bool InfiniteLife = false;
bool InfiniteMana = false;
/** Town spot to move to once the player arrives in town (set by a town warp). */
std::optional<_talker_id> PendingTownSpot;

enum class QuestAction : uint8_t {
	Grant,
	Complete,
	Reset,
};
constexpr int QuestActionCount = 3;

/** Dungeon levels to generate again, applied on arrival in town (leaving a level marks it as visited). */
std::vector<uint8_t> PendingLevelResets;
/** Button that was pressed once and waits for a second press. */
int ConfirmId = 0;
bool PauseWhileOpen = true;
Tab CurrentTab = Tab::Items;
ItemCategory CurrentCategory = ItemCategory::All;
std::string SearchText;
int Scroll = 0;
std::vector<ItemEntry> AllEntries;
std::vector<int> Filtered;
bool EntriesBuilt = false;
bool EntriesHellfire = false;
std::string StatusText;
uint32_t StatusTicks = 0;
std::mt19937 PanelRng { static_cast<uint32_t>(std::chrono::steady_clock::now().time_since_epoch().count()) };

// Button ids
constexpr int IdClose = 1;
constexpr int IdTabBase = 10;       // + Tab
constexpr int IdCategoryBase = 20;  // + ItemCategory
constexpr int IdScrollUp = 40;
constexpr int IdScrollDown = 41;
constexpr int IdClearSearch = 42;
constexpr int IdItemBase = 1000;    // + row (left click = normal, right click = magic)
constexpr int IdInfLife = 100;
constexpr int IdInfMana = 101;
constexpr int IdGold = 102;
constexpr int IdLevelUp = 103;
constexpr int IdLevelMax = 104;
constexpr int IdMaxStats = 105;
constexpr int IdSpells = 106;
constexpr int IdRevealMap = 107;
constexpr int IdHeal = 108;
constexpr int IdPause = 109;
constexpr int IdIdentifyAll = 110;
constexpr int IdWarpDungeonBase = 200; // + level (0..24)
constexpr int IdWarpQuestBase = 300;   // + quest index
constexpr int IdTownFountain = 400;
constexpr int IdTownWirt = 401;
constexpr int IdTownAdria = 402;
constexpr int IdQuestBase = 500; // + quest index * QuestActionCount + QuestAction

std::vector<Button> Buttons;
int ItemRowsVisible = 0;

constexpr int LineHeight = 16;
constexpr UiFlags Font = UiFlags::FontSize12;

Rectangle ToggleButtonRect()
{
	// Top center: the right corner is taken by the touch menu panel on Android.
#ifdef __ANDROID__
	const int w = 110;
	const int h = 26;
#else
	const int w = 78;
	const int h = 18;
#endif
	return { { (gnScreenWidth - w) / 2, 4 }, { w, h } };
}

/** Touch screens have no Alt key, so a button toggles the item names on the ground. */
bool ShowItemLabelsButton()
{
#ifdef __ANDROID__
	return gbRunGame && MyPlayer != nullptr;
#else
	return false;
#endif
}

Rectangle ItemLabelsButtonRect()
{
	const Rectangle toggle = ToggleButtonRect();
	const int gap = 8;
	return { { toggle.position.x - gap - toggle.size.width, toggle.position.y }, toggle.size };
}

Rectangle PanelRect()
{
	const int w = std::min(620, gnScreenWidth - 16);
	const int h = std::min(440, gnScreenHeight - 40);
	return { { (gnScreenWidth - w) / 2, std::max(30, (gnScreenHeight - h) / 2 - 20) }, { w, h } };
}

bool CheatsAllowed()
{
	return !gbIsMultiplayer && gbRunGame && MyPlayer != nullptr;
}

void SetStatus(std::string text)
{
	StatusText = std::move(text);
	StatusTicks = SDL_GetTicks();
}

void SetStatus(std::string_view text)
{
	SetStatus(std::string(text));
}

ItemCategory CategoryOf(const ItemData &data)
{
	if (data.iClass == ICLASS_QUEST)
		return ItemCategory::Quest;
	if (data.iClass == ICLASS_WEAPON)
		return ItemCategory::Weapons;
	if (IsAnyOf(data.iLoc, ILOC_RING, ILOC_AMULET))
		return ItemCategory::Jewelry;
	if (data.iClass == ICLASS_ARMOR)
		return ItemCategory::Armor;
	return ItemCategory::Consumables;
}

void BuildEntries()
{
	if (EntriesBuilt && EntriesHellfire == gbIsHellfire)
		return;
	AllEntries.clear();
	for (size_t i = 0; i < AllItemsList.size(); i++) {
		const ItemData &data = AllItemsList[i];
		if (IsAnyOf(data.iClass, ICLASS_NONE, ICLASS_GOLD) || data.iName.empty())
			continue;
		if (!IsItemAvailable(static_cast<int>(i)))
			continue;
		ItemEntry entry;
		entry.name = std::string(_(data.iName));
		entry.search = AsciiStrToLower(std::string_view(entry.name)) + " " + AsciiStrToLower(std::string_view(data.iName));
		entry.category = CategoryOf(data);
		entry.unique = false;
		entry.index = static_cast<int>(i);
		AllEntries.push_back(std::move(entry));
	}
	for (size_t u = 0; u < UniqueItems.size() && u < 128; u++) {
		const UniqueItem &unique = UniqueItems[u];
		if (unique.UIName.empty())
			continue;
		bool baseAvailable = false;
		for (size_t j = 0; j < AllItemsList.size(); j++) {
			if (AllItemsList[j].iItemId == unique.UIItemId && IsItemAvailable(static_cast<int>(j))) {
				baseAvailable = true;
				break;
			}
		}
		if (!baseAvailable)
			continue;
		ItemEntry entry;
		entry.name = std::string(_(unique.UIName));
		entry.search = AsciiStrToLower(std::string_view(entry.name)) + " " + AsciiStrToLower(std::string_view(unique.UIName));
		entry.category = ItemCategory::Uniques;
		entry.unique = true;
		entry.index = static_cast<int>(u);
		AllEntries.push_back(std::move(entry));
	}
	EntriesBuilt = true;
	EntriesHellfire = gbIsHellfire;
}

void ApplyFilter()
{
	Filtered.clear();
	const std::string needle = AsciiStrToLower(std::string_view(SearchText));
	for (size_t i = 0; i < AllEntries.size(); i++) {
		const ItemEntry &entry = AllEntries[i];
		if (CurrentCategory != ItemCategory::All && entry.category != CurrentCategory)
			continue;
		if (!needle.empty() && entry.search.find(needle) == std::string::npos)
			continue;
		Filtered.push_back(static_cast<int>(i));
	}
	Scroll = std::clamp(Scroll, 0, std::max(0, static_cast<int>(Filtered.size()) - 1));
}

void GiveItemToPlayer(Item &item)
{
	Player &player = *MyPlayer;
	item._iIdentified = true;
	item.updateRequiredStatsCacheForPlayer(player);
	if (AutoPlaceItemInInventory(player, item, true)) {
		CalcPlrInv(player, true);
		SetStatus(StrCat(Tr("Adicionado ao invent\xc3\xa1rio: ", "Added to inventory: ", "A\xc3\xb1""adido al inventario: "), item._iIName));
		return;
	}
	if (ActiveItemCount >= MAXITEMS) {
		SetStatus(Tr("Sem espa\xc3\xa7o para gerar o item.", "No room to spawn the item.", "No hay espacio para crear el objeto."));
		return;
	}
	const int ii = AllocateItem();
	Items[ii] = item;
	GetSuperItemSpace(player.position.tile, static_cast<int8_t>(ii));
	NetSendCmdPItem(false, CMD_SPAWNITEM, Items[ii].position, Items[ii]);
	SetStatus(StrCat(Tr("Invent\xc3\xa1rio cheio, item no ch\xc3\xa3o: ", "Inventory full, item on the floor: ", "Inventario lleno, objeto en el suelo: "), item._iIName));
}

void SpawnBaseItem(int index, bool magic)
{
	const auto idx = static_cast<_item_indexes>(index);
	Item item {};
	const ItemData &data = AllItemsList[index];
	const bool canBeMagic = IsAnyOf(data.iClass, ICLASS_WEAPON, ICLASS_ARMOR) || IsAnyOf(data.iLoc, ILOC_RING, ILOC_AMULET);
	if (magic && canBeMagic) {
		std::uniform_int_distribution<int32_t> dist(0, INT32_MAX);
		for (int attempt = 0; attempt < 64; attempt++) {
			item = {};
			SetRndSeed(dist(PanelRng));
			SetupAllItems(*MyPlayer, item, idx, AdvanceRndSeed(), 60, 1, true, false, 0, true);
			if (item._iMagical != ITEM_QUALITY_NORMAL)
				break;
		}
	} else {
		InitializeItem(item, idx);
		GenerateNewSeed(item);
		SetupItem(item);
	}
	GiveItemToPlayer(item);
}

void SpawnUniqueItem(int uniqueIndex)
{
	const UniqueItem &unique = UniqueItems[uniqueIndex];
	_item_indexes baseIndex = IDI_GOLD;
	for (size_t j = 0; j < AllItemsList.size(); j++) {
		if (AllItemsList[j].iItemId == unique.UIItemId && IsItemAvailable(static_cast<int>(j))) {
			baseIndex = static_cast<_item_indexes>(j);
			break;
		}
	}
	if (baseIndex == IDI_GOLD) {
		SetStatus(Tr("Item base indispon\xc3\xadvel nesta vers\xc3\xa3o.", "Base item not available in this version.", "Objeto base no disponible en esta versi\xc3\xb3n."));
		return;
	}
	const ItemData &baseData = AllItemsList[static_cast<size_t>(baseIndex)];
	std::uniform_int_distribution<int32_t> dist(0, INT32_MAX);
	Item item {};
	bool found = false;
	const uint32_t begin = SDL_GetTicks();
	for (int i = 0; i < 200000 && SDL_GetTicks() - begin < 2000; i++) {
		item = {};
		item._iMiscId = baseData.iMiscId;
		SetRndSeed(dist(PanelRng));
		for (bool &flag : UniqueItemFlags)
			flag = true;
		UniqueItemFlags[uniqueIndex] = false;
		SetupAllItems(*MyPlayer, item, baseIndex, item._iMiscId == IMISC_UNIQUE ? uniqueIndex : AdvanceRndSeed(), unique.UIMinLvl, 1, false, false);
		TryRandomUniqueItem(item, baseIndex, unique.UIMinLvl, 1, false, false);
		SetupItem(item);
		for (bool &flag : UniqueItemFlags)
			flag = false;
		if (item._iMagical == ITEM_QUALITY_UNIQUE && item._iUid == uniqueIndex) {
			found = true;
			break;
		}
	}
	if (!found) {
		SetStatus(Tr("N\xc3\xa3o foi poss\xc3\xadvel gerar este \xc3\xbanico.", "Could not spawn this unique.", "No se pudo crear este \xc3\xbanico."));
		return;
	}
	GiveItemToPlayer(item);
}

void AddGold(int amount)
{
	Player &player = *MyPlayer;
	const int before = player._pGold;
	for (int8_t &itemIndex : player.InvGrid) {
		if (itemIndex < 0)
			continue;
		Item &item = player.InvList[itemIndex != 0 ? itemIndex - 1 : player._pNumInv];
		if (itemIndex != 0) {
			if ((!item.isGold() && !item.isEmpty()) || (item.isGold() && item._ivalue == GOLD_MAX_LIMIT))
				continue;
		} else {
			if (item.isEmpty()) {
				MakeGoldStack(item, 0);
				player._pNumInv++;
				itemIndex = player._pNumInv;
			}
		}
		const int room = GOLD_MAX_LIMIT - item._ivalue;
		if (room >= amount) {
			item._ivalue += amount;
			player._pGold += amount;
			amount = 0;
			break;
		}
		item._ivalue += room;
		amount -= room;
		player._pGold += room;
	}
	for (int8_t &itemIndex : player.InvGrid) {
		// Refresh gold graphics of every stack.
		if (itemIndex > 0) {
			Item &item = player.InvList[itemIndex - 1];
			if (item.isGold())
				SetPlrHandGoldCurs(item);
		}
	}
	CalcPlrInv(player, true);
	SetStatus(StrCat(Tr("Ouro adicionado: ", "Gold added: ", "Oro a\xc3\xb1""adido: "), player._pGold - before));
}

void LevelUp(int levels)
{
	Player &player = *MyPlayer;
	int gained = 0;
	for (int i = 0; i < levels && !player.isMaxCharacterLevel(); i++) {
		player._pExperience = player.getNextExperienceThreshold();
		NextPlrLevel(player);
		gained++;
	}
	RedrawEverything();
	SetStatus(gained > 0 ? StrCat(Tr("N\xc3\xadvel atual: ", "Current level: ", "Nivel actual: "), player.getCharacterLevel()) : std::string(Tr("N\xc3\xadvel m\xc3\xa1ximo j\xc3\xa1 atingido.", "Maximum level already reached.", "Nivel m\xc3\xa1ximo ya alcanzado.")));
}

void MaxStats()
{
	Player &player = *MyPlayer;
	ModifyPlrStr(player, player.GetMaximumAttributeValue(CharacterAttribute::Strength) - player._pBaseStr);
	ModifyPlrMag(player, player.GetMaximumAttributeValue(CharacterAttribute::Magic) - player._pBaseMag);
	ModifyPlrDex(player, player.GetMaximumAttributeValue(CharacterAttribute::Dexterity) - player._pBaseDex);
	ModifyPlrVit(player, player.GetMaximumAttributeValue(CharacterAttribute::Vitality) - player._pBaseVit);
	player.RestoreFullLife();
	player.RestoreFullMana();
	RedrawEverything();
	SetStatus(Tr("Atributos no m\xc3\xa1ximo da classe.", "Attributes at class maximum.", "Atributos al m\xc3\xa1ximo de la clase."));
}

void LearnAllSpells()
{
	Player &player = *MyPlayer;
	for (auto i = static_cast<uint8_t>(SpellID::Firebolt); i < SpellsData.size(); i++) {
		const auto spell = static_cast<SpellID>(i);
		if (GetSpellBookLevel(spell) == -1)
			continue;
		player._pMemSpells |= GetSpellBitmask(spell);
		player._pSplLvl[i] = MaxSpellLevel;
	}
	RedrawEverything();
	SetStatus(StrCat(Tr("Todas as magias no n\xc3\xadvel ", "All spells at level ", "Todos los hechizos a nivel "), static_cast<int>(MaxSpellLevel), "."));
}

void RevealMap()
{
	for (int x = 0; x < DMAXX; x++)
		for (int y = 0; y < DMAXY; y++)
			UpdateAutomapExplorer({ x, y }, MAP_EXP_SHRINE);
	SetStatus(Tr("Mapa do n\xc3\xadvel revelado.", "Level map revealed.", "Mapa del nivel revelado."));
}

void IdentifyAll()
{
	Player &player = *MyPlayer;
	int count = 0;
	for (Item &item : player.InvList) {
		if (!item.isEmpty() && !item._iIdentified) {
			item._iIdentified = true;
			count++;
		}
	}
	for (Item &item : player.InvBody) {
		if (!item.isEmpty() && !item._iIdentified) {
			item._iIdentified = true;
			count++;
		}
	}
	CalcPlrInv(player, true);
	SetStatus(StrCat(Tr("Itens identificados: ", "Items identified: ", "Objetos identificados: "), count));
}

int MaxDungeonLevel()
{
	return gbIsHellfire ? 24 : 16;
}

std::string DungeonLevelName(int level)
{
	if (level == 0)
		return "Tristram";
	if (level <= 4)
		return StrCat(Tr("Catedral ", "Cathedral ", "Catedral "), level);
	if (level <= 8)
		return StrCat(Tr("Catacumbas ", "Catacombs ", "Catacumbas "), level - 4);
	if (level <= 12)
		return StrCat(Tr("Cavernas ", "Caves ", "Cavernas "), level - 8);
	if (level <= 16)
		return StrCat(Tr("Inferno ", "Hell ", "Infierno "), level - 12);
	if (level <= 20)
		return StrCat(Tr("Colmeia ", "Hive ", "Colmena "), level - 16);
	return StrCat(Tr("Cripta ", "Crypt ", "Cripta "), level - 20);
}

bool InTown()
{
	return !setlevel && MyPlayer->isOnLevel(0);
}

/**
 * Moves the player in town to the free tile in front of a towner
 * (Cain stands by the fountain in the middle of town). Towners face south.
 */
bool TeleportToTowner(_talker_id type)
{
	Player &player = *MyPlayer;
	const auto towner = std::find_if(Towners.begin(), Towners.end(), [type](const Towner &t) { return t._ttype == type; });
	if (towner == Towners.end())
		return false;
	const std::optional<Point> destination = FindClosestValidPosition(
	    [&player](Point target) { return PosOkPlayer(player, target); },
	    towner->position + Displacement { 2, 2 }, 0, 6);
	if (!destination)
		return false;

	ClrPlrPath(player);
	player.destAction = ACTION_NONE;
	dPlayer[player.position.tile.x][player.position.tile.y] = 0;
	MarkWalkabilityChanged();
	player.position.tile = *destination;
	player.position.future = *destination;
	player.position.old = *destination;
	player.occupyTile(player.position.tile, false);
	StartStand(player, Direction::North);
	ViewPosition = player.position.tile;
	RedrawEverything();
	return true;
}

/** Goes to a towner: directly when already in town, otherwise after the town warp. */
void WarpToTownSpot(_talker_id type)
{
	if (InTown()) {
		CloseCheatPanel();
		TeleportToTowner(type);
		return;
	}
	PendingTownSpot = type;
	CloseCheatPanel();
	StartNewLvl(*MyPlayer, interface_mode::WM_DIABNEXTLVL, 0);
}

void WarpToDungeon(int level)
{
	Player &player = *MyPlayer;
	if (level > MaxDungeonLevel())
		return;
	if (level == 0) {
		// Town: arrive next to the fountain instead of at the stairs.
		WarpToTownSpot(TOWN_STORY);
		return;
	}
	if (!setlevel && player.isOnLevel(level)) {
		SetStatus(Tr("Voc\xc3\xaa j\xc3\xa1 est\xc3\xa1 neste n\xc3\xadvel.", "You are already on this level.", "Ya est\xc3\xa1s en este nivel."));
		return;
	}
	CloseCheatPanel();
	StartNewLvl(player, (level != 21) ? interface_mode::WM_DIABNEXTLVL : interface_mode::WM_DIABTOWNWARP, level);
}

void WarpToQuest(int questIndex)
{
	const Quest &quest = Quests[questIndex];
	if (quest._qslvl == SL_NONE)
		return;
	if (setlevel && setlvlnum == quest._qslvl) {
		SetStatus(Tr("Voc\xc3\xaa j\xc3\xa1 est\xc3\xa1 neste n\xc3\xadvel.", "You are already on this level.", "Ya est\xc3\xa1s en este nivel."));
		return;
	}
	CloseCheatPanel();
	setlvltype = quest._qlvltype;
	StartNewLvl(*MyPlayer, WM_DIABSETLVL, quest._qslvl);
}

// ---------------------------------------------------------------------------
// Quests
// ---------------------------------------------------------------------------

/** The quests that can be played in the current game. */
std::vector<quest_id> PlayableQuests()
{
	std::vector<quest_id> quests;
	if (gbIsSpawn || UseMultiplayerQuests())
		return quests;
	quests = { Q_BUTCHER, Q_PWATER, Q_SKELKING, Q_LTBANNER, Q_GARBUD, Q_ROCK, Q_BLOOD, Q_SCHAMB, Q_BLIND,
		Q_ZHAR, Q_MUSHROOM, Q_ANVIL, Q_WARLORD, Q_VEIL, Q_BETRAYER, Q_DIABLO };
	if (gbIsHellfire) {
		quests.push_back(sgGameInitInfo.bCowQuest != 0 ? Q_JERSEY : Q_FARMER);
		if (sgGameInitInfo.bTheoQuest != 0)
			quests.push_back(Q_GIRL);
		quests.insert(quests.end(), { Q_DEFILER, Q_GRAVE, Q_NAKRUL });
	}
	return quests;
}

/** Dungeon levels holding the monsters, objects and items of a quest. */
std::vector<uint8_t> QuestLevels(quest_id id)
{
	switch (id) {
	case Q_FARMER:
	case Q_GRAVE:
		return {}; // takes place in town
	case Q_VEIL:
		return { 14, 15 };
	case Q_GIRL:
		return { 19 };
	case Q_JERSEY:
		return { 19, 20 };
	case Q_DIABLO:
		return { 16 }; // the quest data names the level above
	case Q_DEFILER:
		return { 20 };
	case Q_NAKRUL:
		return { 21, 22, 23, 24 };
	default:
		return { QuestsData[id]._qdlvl };
	}
}

/** Items that only make sense while the quest is in progress. */
std::vector<_item_indexes> QuestItems(quest_id id)
{
	switch (id) {
	case Q_ROCK:
		return { IDI_ROCK };
	case Q_MUSHROOM:
		return { IDI_FUNGALTM, IDI_MUSHROOM, IDI_BRAIN, IDI_SPECELIX };
	case Q_LTBANNER:
		return { IDI_BANNER };
	case Q_BLOOD:
		return { IDI_BLDSTONE };
	case Q_ANVIL:
		return { IDI_ANVIL };
	case Q_VEIL:
		return { IDI_GLDNELIX };
	case Q_BETRAYER:
		return { IDI_LAZSTAFF };
	case Q_GRAVE:
		return { IDI_MAPOFDOOM };
	case Q_FARMER:
		return { IDI_RUNEBOMB };
	case Q_JERSEY:
		return { IDI_RUNEBOMB, IDI_BROWNSUIT, IDI_GREYSUIT };
	case Q_GIRL:
		return { IDI_THEODORE };
	case Q_NAKRUL:
		return { IDI_NOTE1, IDI_NOTE2, IDI_NOTE3, IDI_FULLNOTE };
	default:
		return {};
	}
}

bool IsQuestDone(const Quest &quest)
{
	return IsAnyOf(quest._qactive, QUEST_DONE, QUEST_HIVE_DONE);
}

std::string_view QuestName(quest_id id)
{
	return _(QuestsData[id]._qlstr);
}

/** Puts a quest back to how a new game starts it, see InitQuests(). */
void ResetQuestState(quest_id id)
{
	Quest &quest = Quests[id];
	const QuestData &data = QuestsData[id];
	quest._qlevel = data._qdlvl;
	quest._qslvl = data._qslvl;
	quest._qlvltype = data._qlvlt;
	quest._qactive = QUEST_INIT;
	quest._qvar1 = id == Q_LTBANNER ? 1 : 0;
	quest._qvar2 = 0;
	quest._qlog = false;
	quest._qmsg = data._qdmsg;

	if (id == Q_MUSHROOM) {
		SetTownerQuestDialog(TOWN_HEALER, Q_MUSHROOM, TEXT_NONE);
		SetTownerQuestDialog(TOWN_WITCH, Q_MUSHROOM, TEXT_MUSH9);
	} else if (id == Q_BETRAYER && Quests[Q_DIABLO]._qactive == QUEST_ACTIVE) {
		// The way to Diablo opens with the death of Lazarus.
		ResetQuestState(Q_DIABLO);
	} else if (id == Q_JERSEY) {
		// The hive entrance follows the farmer quest in both variants.
		ResetQuestState(Q_FARMER);
	}
	for (const _item_indexes item : QuestItems(id)) {
		while (RemoveInventoryOrBeltItemById(*MyPlayer, item)) { }
	}
	CalcPlrInv(*MyPlayer, true);
}

/** Starts a quest the same way its quest giver does. */
void StartQuest(quest_id id)
{
	Quest &quest = Quests[id];
	quest._qactive = QUEST_ACTIVE;
	quest._qlog = true;
	switch (id) {
	case Q_BUTCHER:
		quest._qvar1 = 1;
		break;
	case Q_LTBANNER:
	case Q_ROCK:
	case Q_ANVIL:
		quest._qvar2 = 1;
		break;
	case Q_SKELKING:
		quest._qvar1 = 1;
		quest._qvar2 = 1;
		break;
	case Q_MUSHROOM:
		while (RemoveInventoryItemById(*MyPlayer, IDI_FUNGALTM)) { }
		quest._qvar1 = QS_TOMEGIVEN;
		break;
	case Q_BETRAYER:
		while (RemoveInventoryItemById(*MyPlayer, IDI_LAZSTAFF)) { }
		quest._qvar1 = 2;
		break;
	case Q_FARMER:
	case Q_JERSEY:
		quest._qvar1 = 1;
		SpawnBaseItem(IDI_RUNEBOMB, false);
		break;
	case Q_GRAVE:
		quest._qvar1 = 1;
		quest._qmsg = TEXT_GRAVE8;
		SpawnBaseItem(IDI_MAPOFDOOM, false);
		break;
	case Q_GIRL:
		quest._qvar1 = 1;
		break;
	default:
		break;
	}
}

/** Finishes a quest and hands over its fixed reward. */
void FinishQuest(quest_id id)
{
	Quest &quest = Quests[id];
	for (const _item_indexes item : QuestItems(id)) {
		while (RemoveInventoryOrBeltItemById(*MyPlayer, item)) { }
	}
	CalcPlrInv(*MyPlayer, true);
	quest._qactive = QUEST_DONE;
	quest._qlog = true;
	switch (id) {
	case Q_BUTCHER:
		SpawnUniqueItem(UITEM_CLEAVER);
		break;
	case Q_SKELKING:
		quest._qvar1 = 1;
		quest._qvar2 = 1; // Ogden still has his thanks to say
		SpawnUniqueItem(UITEM_SKCROWN);
		break;
	case Q_LTBANNER:
		quest._qvar1 = 3;
		quest._qvar2 = 1;
		SpawnUniqueItem(UITEM_HARCREST);
		break;
	case Q_ROCK:
		quest._qvar2 = 1;
		SpawnUniqueItem(UITEM_INFRARING);
		break;
	case Q_ANVIL:
		quest._qvar2 = 1;
		SpawnUniqueItem(UITEM_GRISWOLD);
		break;
	case Q_BLIND:
		SpawnUniqueItem(UITEM_OPTAMULET);
		break;
	case Q_BLOOD:
		SpawnUniqueItem(UITEM_ARMOFVAL);
		break;
	case Q_VEIL:
		SpawnUniqueItem(UITEM_STEELVEIL);
		break;
	case Q_MUSHROOM:
		quest._qvar1 = QS_BRAINGIVEN;
		SpawnBaseItem(IDI_SPECELIX, false);
		break;
	case Q_SCHAMB: {
		uint8_t &guardian = MyPlayer->_pSplLvl[static_cast<int8_t>(SpellID::Guardian)];
		guardian = std::min<uint8_t>(guardian + 1, MaxSpellLevel);
		MyPlayer->_pMemSpells |= GetSpellBitmask(SpellID::Guardian);
		break;
	}
	case Q_BETRAYER:
		quest._qvar1 = 7; // Cain tells about Diablo next
		quest._qvar2 = 2;
		if (!IsQuestDone(Quests[Q_DIABLO]))
			Quests[Q_DIABLO]._qactive = QUEST_ACTIVE;
		break;
	case Q_DIABLO:
		// Same unlock as killing Diablo, without ending the game.
		MyPlayer->pDiabloKillLevel = std::max(MyPlayer->pDiabloKillLevel, static_cast<uint8_t>(sgGameInitInfo.nDifficulty + 1));
		break;
	case Q_JERSEY:
		Quests[Q_FARMER]._qactive = QUEST_DONE; // opens the hive
		SpawnUniqueItem(UITEM_BOVINE);
		break;
	default:
		break; // Pepin and the farmer hand over their rewards themselves
	}
}

/** Forgets a dungeon level so it is generated again, with or without the quest rooms. */
void ForgetLevel(uint8_t level)
{
	MyPlayer->_pLvlVisited[level] = false;
	LevelSeeds[level] = std::nullopt;
}

void ApplyPendingLevelResets()
{
	for (const uint8_t level : PendingLevelResets)
		ForgetLevel(level);
	PendingLevelResets.clear();
}

void RunQuestAction(quest_id id, QuestAction action)
{
	Quest &quest = Quests[id];
	const quest_state before = quest._qactive;

	// A quest decides the layout and the monsters of its level, so the level has to be generated again
	// whenever the quest appears in the game or is played once more.
	bool regenerate = false;
	std::string_view message;
	switch (action) {
	case QuestAction::Grant:
		if (before != QUEST_INIT) {
			regenerate = true;
			ResetQuestState(id);
		}
		StartQuest(id);
		message = Tr("Miss\xc3\xa3o concedida: ", "Quest granted: ", "Misi\xc3\xb3n concedida: ");
		break;
	case QuestAction::Complete:
		if (IsQuestDone(quest))
			return;
		if (before == QUEST_NOTAVAIL) {
			regenerate = true;
			ResetQuestState(id);
		}
		FinishQuest(id);
		message = Tr("Miss\xc3\xa3o conclu\xc3\xad""da: ", "Quest completed: ", "Misi\xc3\xb3n completada: ");
		break;
	case QuestAction::Reset:
		regenerate = true;
		ResetQuestState(id);
		message = Tr("Miss\xc3\xa3o resetada: ", "Quest reset: ", "Misi\xc3\xb3n reiniciada: ");
		break;
	}
	const std::string text = StrCat(message, QuestName(id));

	bool reload = InTown() && (regenerate || action == QuestAction::Complete); // towners and the fountain follow the quests
	if (regenerate) {
		const std::vector<uint8_t> levels = QuestLevels(id);
		for (const uint8_t level : levels) {
			ForgetLevel(level);
			for (Portal &portal : Portals) {
				if (portal.open && !portal.setlvl && portal.level == level)
					portal.open = false;
			}
			if (setlevel || MyPlayer->isOnLevel(level))
				reload = true;
		}
		if (quest._qslvl != SL_NONE) {
			MyPlayer->_pSLvlVisited[quest._qslvl] = false;
			for (Portal &portal : Portals) {
				if (portal.open && portal.setlvl && portal.level == quest._qslvl)
					portal.open = false;
			}
		}
		if (reload)
			PendingLevelResets.insert(PendingLevelResets.end(), levels.begin(), levels.end());
	}

	InitDiabloMsg(text);
	SetStatus(text);
	if (!reload)
		return;

	// Through town: rebuilds the town and leaves the level that is about to change.
	PendingTownSpot = TOWN_STORY;
	CloseCheatPanel();
	StartNewLvl(*MyPlayer, interface_mode::WM_DIABNEXTLVL, 0);
}

// ---------------------------------------------------------------------------
// Drawing helpers
// ---------------------------------------------------------------------------

void DrawFrame(const Surface &out, Rectangle rect, uint8_t border)
{
	DrawHorizontalLine(out, rect.position, rect.size.width, border);
	DrawHorizontalLine(out, { rect.position.x, rect.position.y + rect.size.height - 1 }, rect.size.width, border);
	DrawVerticalLine(out, rect.position, rect.size.height, border);
	DrawVerticalLine(out, { rect.position.x + rect.size.width - 1, rect.position.y }, rect.size.height, border);
}

void DrawButton(const Surface &out, Rectangle rect, std::string_view label, int id, bool active = false, bool enabled = true)
{
	const bool hover = rect.contains(MousePosition);
	FillRect(out, rect.position.x, rect.position.y, rect.size.width, rect.size.height, active ? PAL16_RED + 10 : (hover ? PAL16_GRAY + 12 : PAL16_GRAY + 14));
	DrawFrame(out, rect, active ? PAL16_YELLOW + 2 : PAL16_ORANGE + 6);
	UiFlags color = !enabled ? UiFlags::ColorUiSilverDark : (active ? UiFlags::ColorWhitegold : (hover ? UiFlags::ColorYellow : UiFlags::ColorGold));
	DrawString(out, label, rect, TextRenderOptions { .flags = Font | color | UiFlags::AlignCenter | UiFlags::VerticalCenter });
	if (enabled)
		Buttons.push_back({ rect, id });
}

void DrawCheckbox(const Surface &out, Rectangle rect, std::string_view label, bool checked, int id)
{
	const std::string text = StrCat(checked ? "[X] " : "[  ] ", label);
	DrawButton(out, rect, text, id, checked);
}

void DrawItemsTab(const Surface &out, Rectangle body)
{
	BuildEntries();
	if (Filtered.empty() && (SearchText.empty() && CurrentCategory == ItemCategory::All))
		ApplyFilter();

	// Category row
	int x = body.position.x;
	int y = body.position.y;
	const int catCount = static_cast<int>(ItemCategory::Count);
	int labelsWidth = 0;
	for (int c = 0; c < catCount; c++)
		labelsWidth += GetLineWidth(CategoryLabel(c));
	const int padding = std::max(0, (body.size.width - (catCount - 1) * 4 - labelsWidth) / catCount);
	for (int c = 0; c < catCount; c++) {
		const int catWidth = GetLineWidth(CategoryLabel(c)) + padding;
		DrawButton(out, { { x, y }, { catWidth, 18 } }, CategoryLabel(c), IdCategoryBase + c, static_cast<int>(CurrentCategory) == c);
		x += catWidth + 4;
	}
	y += 24;

	// Search box
	const Rectangle searchRect { { body.position.x, y }, { body.size.width - 70, 18 } };
	FillRect(out, searchRect.position.x, searchRect.position.y, searchRect.size.width, searchRect.size.height, PAL16_GRAY + 15);
	DrawFrame(out, searchRect, PAL16_GRAY + 6);
	const bool blink = (SDL_GetTicks() / 500) % 2 == 0;
	const std::string searchLabel = SearchText.empty() ? std::string(Tr("Digite para buscar...", "Type to search...", "Escribe para buscar...")) : StrCat(SearchText, blink ? "_" : "");
	DrawString(out, searchLabel, { { searchRect.position.x + 6, searchRect.position.y }, { searchRect.size.width - 12, searchRect.size.height } },
	    TextRenderOptions { .flags = Font | (SearchText.empty() ? UiFlags::ColorUiSilverDark : UiFlags::ColorWhite) | UiFlags::VerticalCenter });
	DrawButton(out, { { body.position.x + body.size.width - 64, y }, { 64, 18 } }, Tr("Limpar", "Clear", "Borrar"), IdClearSearch);
	y += 24;

	// List
	const int listBottom = body.position.y + body.size.height - 22;
	const int listHeight = listBottom - y;
	ItemRowsVisible = std::max(1, listHeight / LineHeight);
	const int maxScroll = std::max(0, static_cast<int>(Filtered.size()) - ItemRowsVisible);
	Scroll = std::clamp(Scroll, 0, maxScroll);
	const int listWidth = body.size.width - 26;

	for (int row = 0; row < ItemRowsVisible; row++) {
		const int fi = Scroll + row;
		if (fi >= static_cast<int>(Filtered.size()))
			break;
		const ItemEntry &entry = AllEntries[Filtered[fi]];
		const Rectangle rowRect { { body.position.x, y + row * LineHeight }, { listWidth, LineHeight - 1 } };
		const bool hover = rowRect.contains(MousePosition);
		if (hover)
			FillRect(out, rowRect.position.x, rowRect.position.y, rowRect.size.width, rowRect.size.height, PAL16_RED + 12);
		else if (row % 2 == 0)
			DrawHalfTransparentRectTo(out, rowRect.position.x, rowRect.position.y, rowRect.size.width, rowRect.size.height);
		UiFlags color = entry.unique ? UiFlags::ColorWhitegold : (entry.category == ItemCategory::Quest ? UiFlags::ColorOrange : UiFlags::ColorWhite);
		DrawString(out, entry.name, { { rowRect.position.x + 6, rowRect.position.y }, { rowRect.size.width - 12, rowRect.size.height } },
		    TextRenderOptions { .flags = Font | color | UiFlags::VerticalCenter });
		std::string_view tag = CategoryLabel(static_cast<int>(entry.category));
		DrawString(out, tag, { { rowRect.position.x + 6, rowRect.position.y }, { rowRect.size.width - 12, rowRect.size.height } },
		    TextRenderOptions { .flags = Font | UiFlags::ColorUiSilverDark | UiFlags::AlignRight | UiFlags::VerticalCenter });
		Buttons.push_back({ rowRect, IdItemBase + row });
	}

	// Scrollbar
	const int sbX = body.position.x + body.size.width - 20;
	DrawButton(out, { { sbX, y }, { 20, 20 } }, "^", IdScrollUp);
	DrawButton(out, { { sbX, listBottom - 20 }, { 20, 20 } }, "v", IdScrollDown);
	const int trackTop = y + 22;
	const int trackHeight = std::max(1, listBottom - 22 - trackTop);
	FillRect(out, sbX + 8, trackTop, 4, trackHeight, PAL16_GRAY + 13);
	if (maxScroll > 0) {
		const int thumbH = std::max(10, trackHeight * ItemRowsVisible / static_cast<int>(Filtered.size()));
		const int thumbY = trackTop + (trackHeight - thumbH) * Scroll / maxScroll;
		FillRect(out, sbX + 6, thumbY, 8, thumbH, PAL16_ORANGE + 4);
	}

	DrawString(out, StrCat(Filtered.size(), Tr(" itens  |  Clique: item normal  |  Bot\xc3\xa3o direito / toque longo: m\xc3\xa1gico", " items  |  Click: normal item  |  Right click / long press: magic", " objetos  |  Clic: objeto normal  |  Clic derecho / pulsaci\xc3\xb3n larga: m\xc3\xa1gico")),
	    { { body.position.x, listBottom + 4 }, { body.size.width, 16 } },
	    TextRenderOptions { .flags = Font | UiFlags::ColorUiSilver });
}

void DrawPlayerTab(const Surface &out, Rectangle body)
{
	const Player &player = *MyPlayer;
	const int colW = (body.size.width - 10) / 2;
	const int left = body.position.x;
	const int right = body.position.x + colW + 10;
	int y = body.position.y;
	const int h = 22;
	const int gap = 6;

	DrawCheckbox(out, { { left, y }, { colW, h } }, Tr("Vida infinita (invulner\xc3\xa1vel)", "Infinite life (invulnerable)", "Vida infinita (invulnerable)"), InfiniteLife, IdInfLife);
	DrawCheckbox(out, { { right, y }, { colW, h } }, Tr("Mana infinita", "Infinite mana", "Man\xc3\xa1 infinito"), InfiniteMana, IdInfMana);
	y += h + gap;
	DrawCheckbox(out, { { left, y }, { colW, h } }, Tr("Pausar o jogo com o painel aberto", "Pause the game while the panel is open", "Pausar el juego con el panel abierto"), PauseWhileOpen, IdPause);
	DrawButton(out, { { right, y }, { colW, h } }, Tr("Restaurar vida e mana", "Restore life and mana", "Restaurar vida y man\xc3\xa1"), IdHeal);
	y += h + gap * 3;

	DrawButton(out, { { left, y }, { colW, h } }, Tr("+ 50.000 de ouro", "+ 50,000 gold", "+ 50.000 de oro"), IdGold);
	DrawButton(out, { { right, y }, { colW, h } }, Tr("Subir 1 n\xc3\xadvel", "Level up once", "Subir 1 nivel"), IdLevelUp);
	y += h + gap;
	DrawButton(out, { { left, y }, { colW, h } }, Tr("Atributos no m\xc3\xa1ximo", "Max attributes", "Atributos al m\xc3\xa1ximo"), IdMaxStats);
	DrawButton(out, { { right, y }, { colW, h } }, Tr("Ir ao n\xc3\xadvel m\xc3\xa1ximo", "Go to max level", "Ir al nivel m\xc3\xa1ximo"), IdLevelMax);
	y += h + gap;
	DrawButton(out, { { left, y }, { colW, h } }, Tr("Todas as magias (n\xc3\xadvel 15)", "All spells (level 15)", "Todos los hechizos (nivel 15)"), IdSpells);
	DrawButton(out, { { right, y }, { colW, h } }, Tr("Revelar mapa do n\xc3\xadvel", "Reveal level map", "Revelar mapa del nivel"), IdRevealMap);
	y += h + gap;
	DrawButton(out, { { left, y }, { colW, h } }, Tr("Identificar todos os itens", "Identify all items", "Identificar todos los objetos"), IdIdentifyAll);
	y += h + gap * 3;

	const std::string summary = StrCat(Tr("N\xc3\xadvel ", "Level ", "Nivel "), player.getCharacterLevel(),
	    Tr("   Vida ", "   Life ", "   Vida "), player._pHitPoints.whole(), "/", player._pMaxHP.whole(),
	    Tr("   Mana ", "   Mana ", "   Man\xc3\xa1 "), player._pMana.whole(), "/", player._pMaxMana.whole(),
	    Tr("   Ouro ", "   Gold ", "   Oro "), player._pGold);
	DrawString(out, summary, { { left, y }, { body.size.width, 16 } }, TextRenderOptions { .flags = Font | UiFlags::ColorWhitegold });
	y += 20;
	const std::string attrs = StrCat(Tr("For ", "Str ", "Fue "), player._pStrength, "   Mag ", player._pMagic, Tr("   Des ", "   Dex ", "   Des "), player._pDexterity, "   Vit ", player._pVitality);
	DrawString(out, attrs, { { left, y }, { body.size.width, 16 } }, TextRenderOptions { .flags = Font | UiFlags::ColorUiSilver });
}

void DrawWarpTab(const Surface &out, Rectangle body)
{
	int y = body.position.y;
	DrawString(out, Tr("Masmorra", "Dungeon", "Mazmorra"), { { body.position.x, y }, { body.size.width, 16 } }, TextRenderOptions { .flags = Font | UiFlags::ColorWhitegold });
	y += 18;
	const int cols = 5;
	const int bw = (body.size.width - (cols - 1) * 4) / cols;
	const int bh = 18;
	const int levels = MaxDungeonLevel();
	for (int level = 0; level <= levels; level++) {
		const int col = level % cols;
		const int row = level / cols;
		const Player &player = *MyPlayer;
		const bool here = !setlevel && player.isOnLevel(level);
		DrawButton(out, { { body.position.x + col * (bw + 4), y + row * (bh + 4) }, { bw, bh } }, DungeonLevelName(level), IdWarpDungeonBase + level, here);
	}
	y += ((levels / cols) + 1) * (bh + 4) + 8;

	DrawString(out, Tr("N\xc3\xadveis de miss\xc3\xa3o", "Quest levels", "Niveles de misi\xc3\xb3n"), { { body.position.x, y }, { body.size.width, 16 } }, TextRenderOptions { .flags = Font | UiFlags::ColorWhitegold });
	y += 18;
	const int qcols = 3;
	const int qbw = (body.size.width - (qcols - 1) * 4) / qcols;
	int n = 0;
	for (int q = 0; q < MAXQUESTS; q++) {
		const Quest &quest = Quests[q];
		if (quest._qslvl == SL_NONE)
			continue;
		const bool here = setlevel && setlvlnum == quest._qslvl;
		const int col = n % qcols;
		const int row = n / qcols;
		DrawButton(out, { { body.position.x + col * (qbw + 4), y + row * (bh + 4) }, { qbw, bh } }, _(QuestLevelNames[quest._qslvl]), IdWarpQuestBase + q, here);
		n++;
	}
	y += ((n + qcols - 1) / qcols) * (bh + 4) + 8;

	DrawString(out, Tr("Cidade", "Town", "Ciudad"), { { body.position.x, y }, { body.size.width, 16 } }, TextRenderOptions { .flags = Font | UiFlags::ColorWhitegold });
	y += 18;
	const std::string_view townLabels[] = { Tr("Fonte", "Fountain", "Fuente"), "Wirt", "Adria" };
	for (int t = 0; t < 3; t++) {
		DrawButton(out, { { body.position.x + t * (qbw + 4), y }, { qbw, bh } }, townLabels[t], IdTownFountain + t);
	}
}

void DrawQuestsTab(const Surface &out, Rectangle body)
{
	const std::vector<quest_id> quests = PlayableQuests();
	int y = body.position.y;
	if (quests.empty()) {
		DrawString(out, Tr("Sem miss\xc3\xb5""es nesta vers\xc3\xa3o do jogo.", "No quests in this version of the game.", "Sin misiones en esta versi\xc3\xb3n del juego."), { { body.position.x, y }, { body.size.width, 16 } }, TextRenderOptions { .flags = Font | UiFlags::ColorUiSilver });
		return;
	}

	constexpr int RowHeight = 20;
	ItemRowsVisible = std::max(1, (body.size.height - 18) / RowHeight);
	const int maxScroll = std::max(0, static_cast<int>(quests.size()) - ItemRowsVisible);
	Scroll = std::clamp(Scroll, 0, maxScroll);

	const std::string_view actionLabels[] = { Tr("Conceder", "Grant", "Conceder"), Tr("Concluir", "Complete", "Completar"), Tr("Resetar", "Reset", "Reiniciar") };
	const std::string_view againLabel = Tr("Refazer", "Redo", "Rehacer");
	const std::string_view confirmLabel = Tr("Confirmar?", "Confirm?", "\xc2\xbf""Confirmar?");
	const int bw = 78;
	const int buttonsX = body.position.x + body.size.width - (QuestActionCount * (bw + 4) - 4);
	const int stateWidth = 116;

	for (int row = 0; row < ItemRowsVisible; row++) {
		const int index = Scroll + row;
		if (index >= static_cast<int>(quests.size()))
			break;
		const quest_id q = quests[index];
		const Quest &quest = Quests[q];
		std::string_view state;
		UiFlags color;
		if (quest._qactive == QUEST_NOTAVAIL) {
			state = Tr("N\xc3\xa3o sorteada", "Not in game", "No sorteada");
			color = UiFlags::ColorUiSilverDark;
		} else if (IsQuestDone(quest)) {
			state = Tr("Conclu\xc3\xad""da", "Completed", "Completada");
			color = UiFlags::ColorBlue;
		} else if (quest._qactive == QUEST_INIT) {
			state = Tr("N\xc3\xa3o iniciada", "Not started", "Sin iniciar");
			color = UiFlags::ColorWhite;
		} else {
			state = Tr("Em andamento", "In progress", "En curso");
			color = UiFlags::ColorYellow;
		}
		if (row % 2 == 0)
			DrawHalfTransparentRectTo(out, body.position.x, y, body.size.width, RowHeight - 1);
		DrawString(out, QuestName(q), { { body.position.x + 4, y }, { buttonsX - stateWidth - body.position.x - 8, RowHeight - 1 } },
		    TextRenderOptions { .flags = Font | UiFlags::ColorWhitegold | UiFlags::VerticalCenter });
		DrawString(out, state, { { buttonsX - stateWidth, y }, { stateWidth - 4, RowHeight - 1 } },
		    TextRenderOptions { .flags = Font | color | UiFlags::VerticalCenter });
		for (int a = 0; a < QuestActionCount; a++) {
			const auto action = static_cast<QuestAction>(a);
			const int id = IdQuestBase + static_cast<int>(q) * QuestActionCount + a;
			const bool enabled = action != QuestAction::Complete || !IsQuestDone(quest);
			const bool again = action == QuestAction::Grant && IsNoneOf(quest._qactive, QUEST_NOTAVAIL, QUEST_INIT);
			const std::string_view label = ConfirmId == id ? confirmLabel : (again ? againLabel : actionLabels[a]);
			DrawButton(out, { { buttonsX + a * (bw + 4), y }, { bw, RowHeight - 2 } }, label, id, ConfirmId == id, enabled);
		}
		y += RowHeight;
	}

	if (maxScroll > 0) {
		const int sy = body.position.y + body.size.height - 17;
		DrawButton(out, { { body.position.x + body.size.width - 60, sy }, { 28, 17 } }, "-", IdScrollUp, false, Scroll > 0);
		DrawButton(out, { { body.position.x + body.size.width - 28, sy }, { 28, 17 } }, "+", IdScrollDown, false, Scroll < maxScroll);
	}
	DrawString(out, Tr("O andar da miss\xc3\xa3o \xc3\xa9 gerado de novo quando preciso.", "The quest level is generated again when needed.", "El nivel de la misi\xc3\xb3n se genera de nuevo si hace falta."),
	    { { body.position.x, body.position.y + body.size.height - 16 }, { body.size.width - 70, 16 } }, TextRenderOptions { .flags = Font | UiFlags::ColorUiSilverDark | UiFlags::VerticalCenter });
}

void HandleButton(int id, bool alternate)
{
	if (id >= IdQuestBase && id < IdQuestBase + MAXQUESTS * QuestActionCount) {
		if (ConfirmId != id) {
			ConfirmId = id;
			return;
		}
		ConfirmId = 0;
		const int offset = id - IdQuestBase;
		RunQuestAction(static_cast<quest_id>(offset / QuestActionCount), static_cast<QuestAction>(offset % QuestActionCount));
		return;
	}
	ConfirmId = 0;
	if (id == IdClose) {
		CloseCheatPanel();
		return;
	}
	if (id >= IdTabBase && id < IdTabBase + TabCount) {
		CurrentTab = static_cast<Tab>(id - IdTabBase);
		Scroll = 0;
		return;
	}
	if (id >= IdCategoryBase && id < IdCategoryBase + static_cast<int>(ItemCategory::Count)) {
		CurrentCategory = static_cast<ItemCategory>(id - IdCategoryBase);
		Scroll = 0;
		ApplyFilter();
		return;
	}
	if (id >= IdItemBase) {
		const int fi = Scroll + (id - IdItemBase);
		if (fi < 0 || fi >= static_cast<int>(Filtered.size()))
			return;
		const ItemEntry &entry = AllEntries[Filtered[fi]];
		if (entry.unique)
			SpawnUniqueItem(entry.index);
		else
			SpawnBaseItem(entry.index, alternate);
		return;
	}
	if (id == IdTownFountain || id == IdTownWirt || id == IdTownAdria) {
		WarpToTownSpot(id == IdTownWirt ? TOWN_PEGBOY : (id == IdTownAdria ? TOWN_WITCH : TOWN_STORY));
		return;
	}
	if (id >= IdWarpQuestBase && id < IdWarpQuestBase + MAXQUESTS) {
		WarpToQuest(id - IdWarpQuestBase);
		return;
	}
	if (id >= IdWarpDungeonBase && id <= IdWarpDungeonBase + 24) {
		WarpToDungeon(id - IdWarpDungeonBase);
		return;
	}
	switch (id) {
	case IdScrollUp:
		Scroll = std::max(0, Scroll - std::max(1, ItemRowsVisible - 1));
		break;
	case IdScrollDown:
		Scroll += std::max(1, ItemRowsVisible - 1);
		break;
	case IdClearSearch:
		SearchText.clear();
		Scroll = 0;
		ApplyFilter();
		break;
	case IdInfLife:
		InfiniteLife = !InfiniteLife;
		SetStatus(InfiniteLife ? Tr("Vida infinita ativada.", "Infinite life on.", "Vida infinita activada.") : Tr("Vida infinita desativada.", "Infinite life off.", "Vida infinita desactivada."));
		break;
	case IdInfMana:
		InfiniteMana = !InfiniteMana;
		SetStatus(InfiniteMana ? Tr("Mana infinita ativada.", "Infinite mana on.", "Man\xc3\xa1 infinito activado.") : Tr("Mana infinita desativada.", "Infinite mana off.", "Man\xc3\xa1 infinito desactivado."));
		break;
	case IdPause:
		PauseWhileOpen = !PauseWhileOpen;
		break;
	case IdHeal:
		MyPlayer->RestoreFullLife();
		MyPlayer->RestoreFullMana();
		RedrawComponent(PanelDrawComponent::Health);
		RedrawComponent(PanelDrawComponent::Mana);
		SetStatus(Tr("Vida e mana restauradas.", "Life and mana restored.", "Vida y man\xc3\xa1 restaurados."));
		break;
	case IdGold:
		AddGold(50000);
		break;
	case IdLevelUp:
		LevelUp(1);
		break;
	case IdLevelMax:
		LevelUp(100);
		break;
	case IdMaxStats:
		MaxStats();
		break;
	case IdSpells:
		LearnAllSpells();
		break;
	case IdRevealMap:
		RevealMap();
		break;
	case IdIdentifyAll:
		IdentifyAll();
		break;
	default:
		break;
	}
}

bool HandleClick(Point position, bool alternate)
{
	if (!PanelOpen) {
		if (ShowItemLabelsButton() && ItemLabelsButtonRect().contains(position)) {
			ToggleItemLabelHighlight();
			RedrawEverything();
			return true;
		}
		if (CheatsAllowed() && ToggleButtonRect().contains(position)) {
			ToggleCheatPanel();
			return true;
		}
		return false;
	}
	if (ToggleButtonRect().contains(position)) {
		CloseCheatPanel();
		return true;
	}
	// Buttons are recorded while drawing; iterate newest first.
	for (auto it = Buttons.rbegin(); it != Buttons.rend(); ++it) {
		if (it->rect.contains(position)) {
			HandleButton(it->id, alternate);
			RedrawEverything();
			return true;
		}
	}
	return true; // swallow clicks while the panel is open
}

char KeyToChar(SDL_Keycode key)
{
	const auto code = static_cast<int32_t>(key);
	if (code >= 'a' && code <= 'z')
		return static_cast<char>(code);
	if (code >= '0' && code <= '9')
		return static_cast<char>(code);
	if (code == ' ' || code == '-' || code == '\'')
		return static_cast<char>(code);
	return 0;
}

// Long-press detection for touch screens (alternate action).
uint32_t FingerDownTicks = 0;
Point FingerDownPos {};
bool FingerActive = false;

Point FingerToScreen(float x, float y)
{
	return { static_cast<int>(std::lround(x * gnScreenWidth)), static_cast<int>(std::lround(y * gnScreenHeight)) };
}

} // namespace

bool CheatPanelIsOpen()
{
	return PanelOpen;
}

void ToggleCheatPanel()
{
	if (PanelOpen) {
		CloseCheatPanel();
		return;
	}
	if (!CheatsAllowed())
		return;
	PanelOpen = true;
	BuildEntries();
	ApplyFilter();
	RedrawEverything();
}

void CloseCheatPanel()
{
	PanelOpen = false;
	ConfirmId = 0;
	Buttons.clear();
	RedrawEverything();
}

bool CheatInfiniteLife()
{
	return InfiniteLife && !gbIsMultiplayer;
}

bool CheatInfiniteMana()
{
	return InfiniteMana && !gbIsMultiplayer;
}

bool CheatPanelPausesGame()
{
	return PanelOpen && PauseWhileOpen && !gbIsMultiplayer;
}

void CheatsGameTick()
{
	if (MyPlayer == nullptr || gbIsMultiplayer)
		return;
	Player &player = *MyPlayer;
	if (PendingTownSpot && InTown() && player._pmode == PM_STAND) {
		ApplyPendingLevelResets();
		const _talker_id spot = *PendingTownSpot;
		PendingTownSpot = std::nullopt;
		TeleportToTowner(spot);
	}
	if (InfiniteLife && !player.hasNoLife() && player._pHitPoints < player._pMaxHP) {
		player.RestoreFullLife();
		RedrawComponent(PanelDrawComponent::Health);
	}
	if (InfiniteMana && player._pMana < player._pMaxMana) {
		player.RestoreFullMana();
		RedrawComponent(PanelDrawComponent::Mana);
	}
}

bool CheatPanelHandleEvent(const SDL_Event &event)
{
	if (!CheatsAllowed()) {
		if (PanelOpen)
			CloseCheatPanel();
		return false;
	}

	switch (event.type) {
	case SDL_EVENT_KEY_DOWN: {
		const SDL_Keycode key = SDLC_EventKey(event);
		if (key == SDLK_INSERT || key == SDLK_F10) {
			ToggleCheatPanel();
			return true;
		}
		if (!PanelOpen)
			return false;
		if (key == SDLK_ESCAPE) {
			CloseCheatPanel();
			return true;
		}
		if (key == SDLK_TAB) {
			CurrentTab = static_cast<Tab>((static_cast<int>(CurrentTab) + 1) % TabCount);
			Scroll = 0;
			ConfirmId = 0;
			RedrawEverything();
			return true;
		}
		if (CurrentTab == Tab::Items) {
			if (key == SDLK_BACKSPACE) {
				if (!SearchText.empty())
					SearchText.pop_back();
				Scroll = 0;
				ApplyFilter();
			} else if (key == SDLK_UP) {
				Scroll = std::max(0, Scroll - 1);
			} else if (key == SDLK_DOWN) {
				Scroll++;
			} else if (key == SDLK_PAGEUP) {
				Scroll = std::max(0, Scroll - ItemRowsVisible);
			} else if (key == SDLK_PAGEDOWN) {
				Scroll += ItemRowsVisible;
			} else if (const char c = KeyToChar(key); c != 0 && SearchText.size() < 32) {
				SearchText.push_back(c);
				Scroll = 0;
				ApplyFilter();
			}
		}
		RedrawEverything();
		return true;
	}
	case SDL_EVENT_KEY_UP:
		return PanelOpen;
	case SDL_EVENT_MOUSE_BUTTON_DOWN: {
		const Point position { SDLC_EventButtonIntX(event), SDLC_EventButtonIntY(event) };
		MousePosition = position;
		return HandleClick(position, event.button.button == SDL_BUTTON_RIGHT);
	}
	case SDL_EVENT_MOUSE_BUTTON_UP:
		return PanelOpen;
	case SDL_EVENT_MOUSE_MOTION:
		if (PanelOpen) {
			MousePosition = { SDLC_EventMotionIntX(event), SDLC_EventMotionIntY(event) };
			RedrawEverything();
			return true;
		}
		return false;
#if SDL_VERSION_ATLEAST(2, 0, 0)
	case SDL_EVENT_MOUSE_WHEEL:
		if (PanelOpen) {
			if (IsAnyOf(CurrentTab, Tab::Items, Tab::Quests)) {
				if (SDLC_EventWheelIntY(event) > 0)
					Scroll = std::max(0, Scroll - 3);
				else if (SDLC_EventWheelIntY(event) < 0)
					Scroll += 3;
				RedrawEverything();
			}
			return true;
		}
		return false;
	case SDL_EVENT_FINGER_DOWN: {
		const Point position = FingerToScreen(event.tfinger.x, event.tfinger.y);
		const bool onLabelsButton = ShowItemLabelsButton() && ItemLabelsButtonRect().contains(position);
		if (!PanelOpen && !onLabelsButton && !(CheatsAllowed() && ToggleButtonRect().contains(position)))
			return false;
		FingerActive = true;
		FingerDownTicks = SDL_GetTicks();
		FingerDownPos = position;
		MousePosition = position;
		RedrawEverything();
		return true;
	}
	case SDL_EVENT_FINGER_MOTION: {
		if (!FingerActive)
			return PanelOpen;
		const Point position = FingerToScreen(event.tfinger.x, event.tfinger.y);
		// Drag to scroll the item list.
		if (PanelOpen && IsAnyOf(CurrentTab, Tab::Items, Tab::Quests)) {
			const int dy = position.y - FingerDownPos.y;
			if (std::abs(dy) >= LineHeight) {
				Scroll = std::max(0, Scroll - dy / LineHeight);
				FingerDownPos = position;
				FingerDownTicks = 0; // a drag is not a tap
			}
		}
		MousePosition = position;
		RedrawEverything();
		return true;
	}
	case SDL_EVENT_FINGER_UP: {
		if (!FingerActive)
			return PanelOpen;
		FingerActive = false;
		const Point position = FingerToScreen(event.tfinger.x, event.tfinger.y);
		if (FingerDownTicks != 0) {
			const bool longPress = SDL_GetTicks() - FingerDownTicks > 450;
			HandleClick(position, longPress);
		}
		return true;
	}
#endif
	default:
		break;
	}
	return false;
}

void DrawItemLabelsButton(const Surface &out)
{
	if (!ShowItemLabelsButton() || PanelOpen)
		return;
	const Rectangle rect = ItemLabelsButtonRect();
	const bool on = *GetOptions().Gameplay.showItemLabels;
	FillRect(out, rect.position.x, rect.position.y, rect.size.width, rect.size.height, on ? PAL16_YELLOW + 10 : PAL16_GRAY + 14);
	DrawFrame(out, rect, on ? PAL16_YELLOW + 2 : PAL16_YELLOW + 6);
	DrawString(out, Tr("ITENS", "ITEMS", "OBJETOS"), rect,
	    TextRenderOptions { .flags = Font | (on ? UiFlags::ColorWhitegold : UiFlags::ColorGold) | UiFlags::AlignCenter | UiFlags::VerticalCenter });
}

void DrawCheatPanel(const Surface &out)
{
	DrawItemLabelsButton(out);

	if (!CheatsAllowed()) {
		if (PanelOpen)
			CloseCheatPanel();
		return;
	}

	Buttons.clear();

	// Toggle button (always visible in single player).
	const Rectangle toggle = ToggleButtonRect();
	const bool toggleHover = toggle.contains(MousePosition);
	FillRect(out, toggle.position.x, toggle.position.y, toggle.size.width, toggle.size.height, PanelOpen ? PAL16_RED + 8 : (toggleHover ? PAL16_RED + 11 : PAL16_RED + 13));
	DrawFrame(out, toggle, PAL16_YELLOW + 4);
	DrawString(out, "NEPHALEM", toggle, TextRenderOptions { .flags = Font | UiFlags::ColorWhitegold | UiFlags::AlignCenter | UiFlags::VerticalCenter });

	if (!PanelOpen)
		return;

	const Rectangle panel = PanelRect();
	DrawHalfTransparentRectTo(out, panel.position.x, panel.position.y, panel.size.width, panel.size.height);
	DrawHalfTransparentRectTo(out, panel.position.x, panel.position.y, panel.size.width, panel.size.height);
	DrawHalfTransparentRectTo(out, panel.position.x, panel.position.y, panel.size.width, panel.size.height);
	DrawFrame(out, panel, PAL16_ORANGE + 4);
	DrawFrame(out, { { panel.position.x + 2, panel.position.y + 2 }, { panel.size.width - 4, panel.size.height - 4 } }, PAL16_RED + 6);

	// Header
	const Rectangle header { { panel.position.x + 4, panel.position.y + 4 }, { panel.size.width - 8, 22 } };
	FillRect(out, header.position.x, header.position.y, header.size.width, header.size.height, PAL16_RED + 12);
	DrawString(out, StrCat("NEPHALEM  \xe2\x80\x94  ", Tr("Painel de Trapa\xc3\xa7""as", "Cheat Panel", "Panel de Trucos")), header,
	    TextRenderOptions { .flags = Font | UiFlags::ColorWhitegold | UiFlags::AlignCenter | UiFlags::VerticalCenter });
	DrawButton(out, { { header.position.x + header.size.width - 22, header.position.y + 2 }, { 18, 18 } }, "X", IdClose);

	// Tabs
	const std::string_view TabLabels[] = { Tr("Itens", "Items", "Objetos"), Tr("Jogador", "Player", "Jugador"), "Warp", Tr("Miss\xc3\xb5""es", "Quests", "Misiones") };
	const int tabY = header.position.y + header.size.height + 6;
	const int tabW = (panel.size.width - 16 - (TabCount - 1) * 4) / TabCount;
	for (int t = 0; t < TabCount; t++) {
		DrawButton(out, { { panel.position.x + 8 + t * (tabW + 4), tabY }, { tabW, 20 } }, TabLabels[t], IdTabBase + t, static_cast<int>(CurrentTab) == t);
	}

	const Rectangle body { { panel.position.x + 10, tabY + 28 }, { panel.size.width - 20, panel.size.height - (tabY + 28 - panel.position.y) - 26 } };
	switch (CurrentTab) {
	case Tab::Items:
		DrawItemsTab(out, body);
		break;
	case Tab::Player:
		DrawPlayerTab(out, body);
		break;
	case Tab::Warp:
		DrawWarpTab(out, body);
		break;
	case Tab::Quests:
		DrawQuestsTab(out, body);
		break;
	}

	// Footer / status
	const Rectangle footer { { panel.position.x + 10, panel.position.y + panel.size.height - 22 }, { panel.size.width - 20, 18 } };
	if (!StatusText.empty() && SDL_GetTicks() - StatusTicks < 4000) {
		DrawString(out, StatusText, footer, TextRenderOptions { .flags = Font | UiFlags::ColorYellow | UiFlags::VerticalCenter });
	} else {
		DrawString(out, Tr("Insert/F10: abrir/fechar   Tab: trocar aba   Esc: fechar", "Insert/F10: open/close   Tab: switch tab   Esc: close", "Insert/F10: abrir/cerrar   Tab: cambiar pesta\xc3\xb1""a   Esc: cerrar"), footer,
		    TextRenderOptions { .flags = Font | UiFlags::ColorUiSilverDark | UiFlags::VerticalCenter });
	}
}

} // namespace nephalem
} // namespace devilution
