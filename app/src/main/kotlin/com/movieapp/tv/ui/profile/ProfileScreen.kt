package com.movieapp.tv.ui.profile

import com.movieapp.tv.ui.common.requestFocusIfAttached
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.domain.Profile
import com.movieapp.tv.ui.theme.Accent
import com.movieapp.tv.ui.theme.AccentForeground
import com.movieapp.tv.ui.theme.Muted

@Composable
fun ProfileScreen(onProfileChosen: () -> Unit) {
  val session = LocalAppContainer.current.session
  val activeProfileId by session.activeProfileId.collectAsState()
  val profiles = remember { session.profiles() }
  val firstCard = remember { FocusRequester() }

  Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 40.dp)) {
    Text("Chọn hồ sơ", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
    Text("Chọn hồ sơ để xem lịch sử và tiến độ xem phim của bạn", fontSize = 14.sp, color = Muted, modifier = Modifier.padding(bottom = 32.dp))
    Row {
      profiles.forEachIndexed { index, profile ->
        ProfileCard(
          profile = profile,
          isActive = profile.id == activeProfileId,
          onSelect = {
            session.selectProfile(profile.id)
            onProfileChosen()
          },
          modifier = if (index == 0) Modifier.focusRequester(firstCard) else Modifier,
        )
      }
    }
  }
  LaunchedEffect(Unit) { firstCard.requestFocusIfAttached() }
}

@Composable
private fun ProfileCard(profile: Profile, isActive: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
  var focused by remember { mutableStateOf(false) }
  Surface(
    onClick = onSelect,
    modifier = modifier.padding(end = 24.dp).width(140.dp).onFocusChanged { focused = it.isFocused },
    colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
  ) {
    Column(Modifier.width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      val ring = when {
        focused -> Color.White
        isActive -> Accent
        else -> Color.Transparent
      }
      AsyncImage(
        model = profile.avatarUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(96.dp).clip(CircleShape).border(BorderStroke(4.dp, ring), CircleShape),
      )
      Text(
        profile.name,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        color = if (focused || isActive) Color.White else Muted,
        modifier = Modifier.padding(top = 12.dp),
      )
      if (isActive) {
        Text(
          "Đang dùng",
          fontSize = 12.sp,
          color = AccentForeground,
          modifier = Modifier.padding(top = 4.dp).background(Accent, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
    }
  }
}
