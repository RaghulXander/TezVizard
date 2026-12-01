package dev.tezvizard.personalization

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Accent(val label: String, val color: Color) {
    SKY("Sky", Color(0xFF9DD4FF)),
    MINT("Mint", Color(0xFFA8E6CF)),
    AMBER("Amber", Color(0xFFFFCB83)),
}

private enum class PersonalizationFont(val label: String, val family: FontFamily) {
    ATKINSON(
        "Atkinson Hyperlegible",
        FontFamily(Font(R.font.atkinson_regular), Font(R.font.atkinson_bold, FontWeight.Bold)),
    ),
    BARLOW(
        "Barlow",
        FontFamily(Font(R.font.barlow_regular), Font(R.font.barlow_bold, FontWeight.Bold)),
    ),
    SYSTEM("System", FontFamily.Default),
}

val LocalPersonalizationFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }
val TezVizardBrandFont = PersonalizationFont.BARLOW.family

class PersonalizationStore(context: Context) {
    private val prefs = context.getSharedPreferences("personalization", Context.MODE_PRIVATE)
    val name: String
        get() = prefs.getString("name", "").orEmpty()
    val accent: Accent
        get() = Accent.entries.firstOrNull { it.name == prefs.getString("accent", null) } ?: Accent.SKY
    val setupComplete: Boolean
        get() = prefs.getBoolean("setup_complete", false)

    internal val fontName: String?
        get() = prefs.getString("font", null)

    internal fun save(name: String, accent: Accent, fontName: String) {
        prefs.edit()
            .putString("name", name.trim())
            .putString("accent", accent.name)
            .putString("font", fontName)
            .putBoolean("setup_complete", true)
            .apply()
    }
}

@Composable
fun PersonalizationScreen(
    title: String,
    store: PersonalizationStore,
    showSetupOnLaunch: Boolean = true,
    backgroundColor: Color = Color(0xFF101820),
    textColor: Color = Color.White,
    accentTextColor: Color? = null,
    brand: @Composable (Modifier) -> Unit = { TezVizardMark(it) },
    homeContent: (@Composable (String, Color, () -> Unit) -> Unit)? = null,
    action: @Composable (String, () -> Unit) -> Unit,
) {
    var savedName by rememberSaveable { mutableStateOf(store.name) }
    var savedAccent by rememberSaveable { mutableStateOf(store.accent) }
    var savedFont by rememberSaveable {
        mutableStateOf(
            PersonalizationFont.entries.firstOrNull { it.name == store.fontName }
                ?: PersonalizationFont.ATKINSON,
        )
    }
    var font by rememberSaveable { mutableStateOf(savedFont) }
    var setupComplete by rememberSaveable { mutableStateOf(store.setupComplete) }
    var editing by rememberSaveable { mutableStateOf(showSetupOnLaunch && !setupComplete) }
    var name by rememberSaveable { mutableStateOf(savedName) }
    var accent by rememberSaveable { mutableStateOf(savedAccent) }
    var nameFocused by remember { mutableStateOf(false) }
    val displayedAccent = if (editing) accent else savedAccent
    val family = (if (editing) font else savedFont).family
    val editPersonalization = {
        name = savedName
        accent = savedAccent
        font = savedFont
        editing = true
    }

    CompositionLocalProvider(LocalPersonalizationFont provides family) {
        if (!editing && homeContent != null) {
            homeContent(savedName, savedAccent.color, editPersonalization)
            return@CompositionLocalProvider
        }
        val save = {
            store.save(name, accent, font.name)
            savedName = store.name
            savedAccent = accent
            savedFont = font
            setupComplete = true
            editing = false
        }
        Column(
            Modifier.fillMaxSize().background(backgroundColor)
                .windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                brand(Modifier.size(36.dp))
                BasicText(
                    if (editing) "Personalize" else title,
                    Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = family, color = textColor, fontSize = 21.sp, fontWeight = FontWeight.Bold),
                )
                if (editing) {
                    if (setupComplete || !showSetupOnLaunch) action("Cancel") { editing = false }
                    action(if (setupComplete || !showSetupOnLaunch) "Save" else "Continue", save)
                }
            }
            Box(Modifier.widthIn(max = 560.dp).fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (editing) {
                        val fieldShape = RoundedCornerShape(14.dp)
                        Column(
                            Modifier.fillMaxWidth().clip(fieldShape).background(textColor.copy(alpha = .07f)).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BasicText("Display name", style = TextStyle(fontFamily = family, color = textColor, fontWeight = FontWeight.Bold))
                            BasicTextField(
                                value = name,
                                onValueChange = { if (it.codePointCount(0, it.length) <= 32) name = it },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = family, color = textColor, fontSize = 18.sp),
                                cursorBrush = SolidColor(accentTextColor ?: accent.color),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                                modifier = Modifier.fillMaxWidth()
                                    .semantics { contentDescription = "Display name" }
                                    .onFocusChanged { nameFocused = it.isFocused }
                                    .border(2.dp, if (nameFocused) accentTextColor ?: accent.color else textColor.copy(alpha = .25f), fieldShape)
                                    .padding(10.dp),
                                decorationBox = { field ->
                                    Box {
                                        if (name.isEmpty()) BasicText(
                                            "Optional", style = TextStyle(fontFamily = family, color = textColor.copy(alpha = .64f), fontSize = 18.sp),
                                        )
                                        field()
                                    }
                                },
                            )
                        }
                        Column(
                            Modifier.fillMaxWidth().clip(fieldShape).background(textColor.copy(alpha = .07f)).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BasicText("Appearance", style = TextStyle(fontFamily = family, color = textColor, fontWeight = FontWeight.Bold))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                BasicText("Accent color", style = TextStyle(fontFamily = family, color = textColor))
                                action(accent.label) { accent = Accent.entries[(accent.ordinal + 1) % Accent.entries.size] }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                BasicText("Font", style = TextStyle(fontFamily = family, color = textColor))
                                action(font.label) { font = PersonalizationFont.entries[(font.ordinal + 1) % PersonalizationFont.entries.size] }
                            }
                            BasicText(
                                if (name.isBlank()) "Welcome home" else "Welcome, $name",
                                style = TextStyle(fontFamily = family, color = accentTextColor ?: displayedAccent.color, fontSize = 21.sp),
                            )
                        }
                    } else {
                        BasicText(
                            if (savedName.isBlank()) "Welcome" else "Welcome, $savedName",
                            style = TextStyle(fontFamily = family, color = textColor, fontSize = 28.sp, fontWeight = FontWeight.Bold),
                        )
                        action("Personalization", editPersonalization)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
