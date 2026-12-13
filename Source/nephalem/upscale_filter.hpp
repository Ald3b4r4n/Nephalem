/**
 * @file nephalem/upscale_filter.hpp
 *
 * Nephalem: GPU upscaling filters (AMD FidelityFX Super Resolution 1.0
 * EASU + RCAS, RCAS sharpening, sharp pixels and CRT) injected into the
 * SDL OpenGL / OpenGL ES 2 renderer.
 */
#pragma once

#ifdef USE_SDL3
#include <SDL3/SDL_render.h>
#else
#include <SDL.h>
#endif

namespace devilution {
namespace nephalem {

/** @brief Selects an OpenGL based SDL renderer so the filters can run. Call before SDL_CreateRenderer. */
void PrepareRendererHints();

/**
 * @brief Draws `texture` (the game frame, already updated) to the window with the selected filter.
 * @return false when the filter is off or unavailable; the caller must then draw the texture itself.
 */
bool PresentWithUpscaleFilter(SDL_Renderer *renderer, SDL_Texture *texture);

} // namespace nephalem
} // namespace devilution
