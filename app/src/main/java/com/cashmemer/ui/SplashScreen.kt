package com.cashmemer.ui

import com.cashmemer.ui.components.AppleText
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.cashmemer.ui.effects.GreatVibes
import com.cashmemer.R
import com.cashmemer.core.ui.theme.Holiday

/**
 * The screen shown for a beat while the app starts. Logo and name centred, with
 * the copyright line beneath — nothing that needs data, so it can paint instantly
 * over the plain window background that used to flash on launch.
 */
@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (Holiday.NEW_YEAR) {
                Text(
                    text = "Happy New Year",
                    style = TextStyle(
                        fontFamily = GreatVibes,
                        fontSize = 46.sp,
                        brush = Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFE0A030), Color(0xFFFF5C99))),
                        shadow = Shadow(Color(0xFFE0A030).copy(alpha = 0.55f), blurRadius = 18f),
                    ),
                )
                Spacer(Modifier.height(14.dp))
            }
            Box(contentAlignment = Alignment.TopCenter) {
                Image(
                    painter = painterResource(R.drawable.ic_brand_mark),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(144.dp),
                )
                if (Holiday.CHRISTMAS) {
                    androidx.compose.foundation.Canvas(Modifier.size(width = 126.dp, height = 20.dp)) {
                        val cap = Path().apply {
                            moveTo(size.width * 0.04f, size.height * 0.72f)
                            quadraticTo(size.width * 0.50f, size.height * 0.02f, size.width * 0.96f, size.height * 0.72f)
                            quadraticTo(size.width * 0.50f, size.height * 0.52f, size.width * 0.04f, size.height * 0.72f)
                            close()
                        }
                        drawPath(cap, Color.White)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            AppleText(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            AppleText(
                text = stringResource(R.string.splash_copyright),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
}
