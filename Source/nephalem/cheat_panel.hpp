/**
 * @file nephalem/cheat_panel.hpp
 *
 * Nephalem: in-game cheat panel (items, player, warp).
 * Toggle with the Insert key, F10 or the on-screen "NEPHALEM" button.
 * Only available in single player games.
 */
#pragma once

#ifdef USE_SDL3
#include <SDL3/SDL_events.h>
#else
#include <SDL.h>
#endif

#include "engine/surface.hpp"

namespace devilution {
namespace nephalem {

/** @brief Whether the cheat panel is currently shown. */
bool CheatPanelIsOpen();

/** @brief Opens or closes the cheat panel (single player only). */
void ToggleCheatPanel();

/** @brief Closes the panel and clears state, e.g. when leaving a game. */
void CloseCheatPanel();

/**
 * @brief Feeds an input event to the panel.
 * @return true if the event was consumed and must not reach the game.
 */
bool CheatPanelHandleEvent(const SDL_Event &event);

/** @brief Draws the panel (and its toggle button) on top of the game. */
void DrawCheatPanel(const Surface &out);

/** @brief Applies persistent cheats; called once per game logic tick. */
void CheatsGameTick();

/** @brief True when the local player must not take damage. */
bool CheatInfiniteLife();

/** @brief True when the local player's mana is kept full. */
bool CheatInfiniteMana();

/** @brief True while the panel pauses the single player game. */
bool CheatPanelPausesGame();

} // namespace nephalem
} // namespace devilution
