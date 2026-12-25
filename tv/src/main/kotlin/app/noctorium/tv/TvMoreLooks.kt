package app.noctorium.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Typography
import app.noctorium.settings.FontChoice
import app.noctorium.settings.NowPlayingBackdrop
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sin

/*
 * 0.56 on the television: the typeface chosen, and two of the moving now playing backdrops -- the slow zoom and the
 * aura -- kept slow and calm, and with no beat, for a screen across the room.
 */

private val families = ConcurrentHashMap<FontChoice, FontFamily>()

/** The family [this] means: the platform's three, or one of core's built-in files copied once into the cache. */
internal fun FontChoice.tvFamily(): FontFamily = when (val font = drawn) {
    FontChoice.DEFAULT -> FontFamily.Default
    FontChoice.SERIF -> FontFamily.Serif
    FontChoice.MONO -> FontFamily.Monospace
    else -> families.getOrPut(font) {
        runCatching {
            val dir = File(System.getProperty("java.io.tmpdir") ?: error("no cache"), "noctorium-fonts").apply { mkdirs() }
            fun file(path: String): File = File(dir, path.substringAfterLast('/')).also { out ->
                if (out.length() > 0L) return@also
                val part = File(dir, out.name + ".part")
                FontChoice::class.java.classLoader!!.getResourceAsStream(path)!!.use { input -> part.outputStream().use(input::copyTo) }
                part.renameTo(out)
            }
            FontFamily(listOfNotNull(Font(file(font.regularFile!!), FontWeight.Normal), font.boldFile?.let { Font(file(it), FontWeight.Bold) }))
        }.getOrDefault(FontFamily.Default)
    }
}

/** The TV's type scale in [font], its sizes by the font's own factor so pixel faces fit; the default untouched. */
internal fun tvTypography(font: FontChoice): Typography {
    val base = Typography()
    if (font == FontChoice.DEFAULT) return base
    val family = font.tvFamily()
    fun TextStyle.inFamily() = copy(fontFamily = family, fontSize = fontSize * font.scale, lineHeight = lineHeight * font.scale)
    return Typography(
        displayLarge = base.displayLarge.inFamily(),
        displayMedium = base.displayMedium.inFamily(),
        displaySmall = base.displaySmall.inFamily(),
        headlineLarge = base.headlineLarge.inFamily(),
        headlineMedium = base.headlineMedium.inFamily(),
        headlineSmall = base.headlineSmall.inFamily(),
        titleLarge = base.titleLarge.inFamily(),
        titleMedium = base.titleMedium.inFamily(),
        titleSmall = base.titleSmall.inFamily(),
        bodyLarge = base.bodyLarge.inFamily(),
        bodyMedium = base.bodyMedium.inFamily(),
        bodySmall = base.bodySmall.inFamily(),
        labelLarge = base.labelLarge.inFamily(),
        labelMedium = base.labelMedium.inFamily(),
        labelSmall = base.labelSmall.inFamily(),
    )
}

/** Whether [backdrop] is one the TV draws moving. */
internal val NowPlayingBackdrop.onTv: Boolean get() = this == NowPlayingBackdrop.DRIFT || this == NowPlayingBackdrop.AURA

/** The slow zoom or the aura behind now playing, at about fifteen pictures a second. */
@Composable
internal fun TvMovingBackdrop(artworkUrl: String, backdrop: NowPlayingBackdrop, page: Color, glow: Color) {
    val time = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            withFrameMillis { time.longValue = it - start }
            delay(66)
        }
    }
    val now by time
    Box(Modifier.fillMaxSize().background(page).clipToBounds()) {
        if (backdrop == NowPlayingBackdrop.DRIFT) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val t = now / 1000f
                    val zoom = 1.25f + .1f * sin(t * .04f)
                    scaleX = zoom
                    scaleY = zoom
                    translationX = size.width * .05f * sin(t * .027f)
                    translationY = size.height * .04f * sin(t * .037f + 1f)
                    alpha = .3f
                }.then(if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(32.dp) else Modifier),
            )
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(page.copy(alpha = .4f), page))))
        } else {
            Box(Modifier.fillMaxSize().drawBehind {
                val breathe = .5f + .5f * sin(now / 1000f * .6f)
                val radius = size.maxDimension * (.4f + .08f * breathe)
                val centre = Offset(size.width * .3f, size.height / 2)
                drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = .4f), glow.copy(alpha = .12f), Color.Transparent), centre, radius), radius, centre)
            })
        }
    }
}
