package tv.sakura.app.feature.voiceartist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.VoiceArtistResponse
import tv.sakura.app.core.data.VoicedCharacter
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.sakuraViewModel
import tv.sakura.app.core.toLoad
import tv.sakura.app.navigation.LocalNavigator
import tv.sakura.app.navigation.VoiceArtistRoute
import tv.sakura.app.ui.components.BackTopBar
import tv.sakura.app.ui.components.ErrorState
import tv.sakura.app.ui.components.Pill
import tv.sakura.app.ui.components.PosterImage
import tv.sakura.app.ui.components.ScoreBadge
import tv.sakura.app.ui.components.SkeletonBox
import tv.sakura.app.ui.components.pressable
import tv.sakura.app.ui.theme.SakuraColors

class VoiceArtistViewModel(private val app: AppContainer, private val name: String) : ViewModel() {
    private val _state = MutableStateFlow<Load<VoiceArtistResponse>>(Load.Loading)
    val state = _state.asStateFlow()
    init { load() }
    fun load() = viewModelScope.launch {
        _state.value = Load.Loading
        _state.value = apiCall { app.api.voiceArtist(name) }.toLoad()
    }
}

@Composable
fun VoiceArtistScreen(route: VoiceArtistRoute) {
    val vm = sakuraViewModel(key = "va:${route.name}") { VoiceArtistViewModel(it, route.name) }
    val state by vm.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    Scaffold(containerColor = SakuraColors.Background, topBar = { BackTopBar(route.name) }) { padding ->
        when (val s = state) {
            is Load.Loading -> Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(5) { SkeletonBox(Modifier.fillMaxWidth().height(120.dp), RoundedCornerShape(16.dp)) }
            }
            is Load.Failed -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { ErrorState(s.message, { vm.load() }) }
            is Load.Ready -> {
                // The character the user came from goes first, like the website.
                val chars = s.data.characters.sortedByDescending { it.characterName.equals(route.character, ignoreCase = true) }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item(key = "head") {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                .background(Brush.horizontalGradient(listOf(SakuraColors.RedDark.copy(alpha = 0.5f), SakuraColors.Surface)))
                                .padding(18.dp),
                        ) {
                            Text("🎙️ ${s.data.voiceArtist.name}", style = MaterialTheme.typography.headlineSmall)
                            s.data.voiceArtist.nameJapanese?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = SakuraColors.TextSecondary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("${s.data.voiceArtist.totalCharacters} roles", style = MaterialTheme.typography.labelLarge, color = SakuraColors.Red)
                        }
                    }
                    items(chars, key = { it.animeId + it.characterName }) { c ->
                        RoleCard(c, highlighted = c.characterName.equals(route.character, ignoreCase = true)) {
                            navigator.animeId(c.animeId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleCard(c: VoicedCharacter, highlighted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(SakuraColors.Surface)
            .border(1.dp, if (highlighted) SakuraColors.Red else SakuraColors.Outline, RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PosterImage(c.characterImage, Modifier.width(70.dp).aspectRatio(2f / 3f), shape = RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(c.characterName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            c.characterRole?.let { Pill(it, color = SakuraColors.SurfaceHighest) }
            Text(c.animeTitle.orEmpty(), style = MaterialTheme.typography.bodySmall, color = SakuraColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ScoreBadge(c.animeScore)
        }
        Spacer(Modifier.width(8.dp))
        PosterImage(c.animeImage, Modifier.width(52.dp).aspectRatio(2f / 3f), shape = RoundedCornerShape(8.dp))
    }
}
