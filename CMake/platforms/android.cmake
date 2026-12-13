# Cross-compiling for Android.

# General build options.
set(BUILD_TESTING OFF)

# Disable all system dependencies.
# All of these will be fetched via FetchContent and linked statically.
set(DEVILUTIONX_SYSTEM_SDL2 OFF)

# JNI source directory
list(APPEND DEVILUTIONX_PLATFORM_SUBDIRECTORIES platform/android)
list(APPEND DEVILUTIONX_PLATFORM_LINK_LIBRARIES libdevilutionx_android)

# Static SDL2 on Android requires Position Independent Code.
set(SDL_STATIC_PIC ON)

set(DEVILUTIONX_SYSTEM_SDL_IMAGE OFF)
set(DEVILUTIONX_SYSTEM_SDL_AUDIOLIB OFF)
set(DEVILUTIONX_SYSTEM_LIBSODIUM OFF)
set(DEVILUTIONX_SYSTEM_LIBPNG OFF)
set(DEVILUTIONX_SYSTEM_BZIP2 OFF)

# Package the assets with the APK.
set(BUILD_ASSETS_MPQ OFF)
# Nephalem: the launcher's Gradle build passes a generated assets directory.
if(NOT NEPHALEM_ANDROID_ASSETS_DIR)
  set(NEPHALEM_ANDROID_ASSETS_DIR "${CMAKE_CURRENT_SOURCE_DIR}/launcher/android/build/generated/engine-assets")
endif()
set(DEVILUTIONX_ASSETS_OUTPUT_DIRECTORY "${NEPHALEM_ANDROID_ASSETS_DIR}/assets")
set(DEVILUTIONX_MODS_MPQ_DIRECTORY "${NEPHALEM_ANDROID_ASSETS_DIR}/mods")

# Disable sanitizers. They're not supported out-of-the-box.
set(ASAN OFF)
set(UBSAN OFF)

# Disable in-game options to exit the game.
set(NOEXIT ON)
