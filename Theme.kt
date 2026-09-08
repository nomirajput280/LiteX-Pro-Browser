package com.litex.pro.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme=darkColorScheme(primary=ElectricBlue,secondary=NeonCyan,tertiary=BrightGreen,background=DeepBlack,surface=DarkSurface,onPrimary=PureWhite,onSecondary=DeepBlack,onBackground=PureWhite,onSurface=PureWhite)
private val LightColorScheme=lightColorScheme(primary=ElectricBlue,secondary=Color(0xFF006D77),tertiary=Color(0xFF008A4A),background=Color(0xFFF7F9FC),surface=Color.White,onPrimary=Color.White,onSecondary=Color.White,onBackground=Color(0xFF111318),onSurface=Color(0xFF111318))

@Composable
fun LiteXProTheme(darkTheme:Boolean=true,content: @Composable () -> Unit){
    val useDark=darkTheme
    val scheme=if(useDark)DarkColorScheme else LightColorScheme
    val view=LocalView.current
    if(!view.isInEditMode)SideEffect{val window=(view.context as Activity).window;window.statusBarColor=scheme.background.toArgb();window.navigationBarColor=scheme.background.toArgb();WindowCompat.getInsetsController(window,view).isAppearanceLightStatusBars=!useDark}
    MaterialTheme(colorScheme=scheme,typography=Typography,content=content)
}
