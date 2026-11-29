package com.aliveplay.tv.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.tv.material3.Text
import com.aliveplay.tv.data.db.VideoEntity
import com.aliveplay.tv.data.repo.LibraryRepository
import com.aliveplay.tv.domain.model.displayTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ActionsViewModel @Inject constructor(private val repo: LibraryRepository) : ViewModel() {
    fun setFavorite(v: VideoEntity, fav: Boolean) = repo.setFavorite(v.id, fav)
    fun resetPosition(v: VideoEntity) = repo.resetPosition(v.id)
}

/** Long-press menu for a video. */
@Composable
fun VideoActionDialog(
    video: VideoEntity,
    onPlay: () -> Unit,
    onDismiss: () -> Unit,
    vm: ActionsViewModel = hiltViewModel(),
) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    GlassDialog(onDismiss) {
        Text(video.displayTitle(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2)
        PillButton("Play", { onDismiss(); onPlay() }, focusRequester = fr)
        if (video.lastPositionMs > 0) PillButton("Play from start", { vm.resetPosition(video); onDismiss(); onPlay() })
        PillButton(if (video.isFavorite) "Remove from favorites" else "Add to favorites", { vm.setFavorite(video, !video.isFavorite); onDismiss() })
        PillButton("Cancel", onDismiss)
    }
}
