package io.github.ald3b4r4n.nephalem.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.ald3b4r4n.nephalem.ui.screens.AboutScreen
import io.github.ald3b4r4n.nephalem.ui.screens.CheatsScreen
import io.github.ald3b4r4n.nephalem.ui.screens.GraphicsScreen
import io.github.ald3b4r4n.nephalem.ui.screens.HomeScreen
import io.github.ald3b4r4n.nephalem.ui.theme.Brand
import io.github.ald3b4r4n.nephalem.ui.theme.NephalemTheme

/** Raiz do launcher: navegação lateral em telas largas e inferior no celular. */
@Composable
fun NephalemApp(state: AppState) {
    NephalemTheme {
        val current by state.current.collectAsState()
        val settings by state.settings.collectAsState()
        val hero = remember { state.platform.imageResource("hero.jpg") }
        val icon = remember { state.platform.imageResource("nephalem.png") }

        // Troca de idioma recompõe toda a interface com os textos novos.
        key(settings.language) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Night)) {
            val wide = maxWidth >= 760.dp
            val compactHeight = maxHeight < 520.dp
            // No celular em pé a arte entra inteira na tela inicial, como uma pintura sob o título.
            val heroInline = !wide && !compactHeight
            val sharpBackground = current == Screen.HOME && !heroInline

            // Arte de fundo: nítida na tela inicial larga, desfocada (só ambiência) nos demais casos.
            if (hero != null) {
                Image(
                    hero,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (sharpBackground) Modifier else Modifier.blur(18.dp).alpha(0.35f)),
                )
            }
            Box(Modifier.fillMaxSize().background(Brand.heroScrim))
            if (!sharpBackground) Box(Modifier.fillMaxSize().background(Color(0xAA0B0607)))
            if (current == Screen.HOME && heroInline) Box(Modifier.fillMaxSize().background(Brand.skyGlow))

            val content: @Composable (Modifier) -> Unit = { mod ->
                AnimatedContent(
                    targetState = current,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = mod,
                    label = "screen",
                ) { screen ->
                    when (screen) {
                        Screen.HOME -> HomeScreen(state, wide = wide, compactHeight = compactHeight, hero = if (heroInline) hero else null)
                        Screen.GRAPHICS -> GraphicsScreen(state, wide = wide)
                        Screen.CHEATS -> CheatsScreen(state, wide = wide)
                        Screen.ABOUT -> AboutScreen(state)
                    }
                }
            }

            if (wide) {
                Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    NavigationRail(
                        containerColor = Color(0xCC0B0607),
                        header = {
                            if (icon != null) {
                                Image(icon, "Nephalem", Modifier.padding(top = 12.dp, bottom = 20.dp).size(52.dp).clip(RoundedCornerShape(12.dp)))
                            }
                        },
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(8.dp))
                        Screen.entries.forEach { s ->
                            NavigationRailItem(
                                selected = current == s,
                                onClick = { state.go(s) },
                                icon = { Icon(s.icon, s.label) },
                                label = { Text(s.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = Brand.Gold,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = Brand.Ash,
                                    unselectedTextColor = Brand.Ash,
                                ),
                            )
                        }
                    }
                    content(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    content(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)))
                    NavigationBar(containerColor = Color(0xEE0B0607)) {
                        Screen.entries.forEach { s ->
                            NavigationBarItem(
                                selected = current == s,
                                onClick = { state.go(s) },
                                icon = { Icon(s.icon, s.label) },
                                label = { Text(s.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = Brand.Gold,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = Brand.Ash,
                                    unselectedTextColor = Brand.Ash,
                                ),
                            )
                        }
                    }
                }
            }

            SnackbarHost(state.snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = if (wide) 24.dp else 96.dp))
        }
        }
    }
}

