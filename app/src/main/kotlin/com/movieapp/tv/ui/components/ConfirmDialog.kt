package com.movieapp.tv.ui.components

import com.movieapp.tv.ui.common.requestFocusIfAttached
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text
import com.movieapp.tv.ui.theme.Muted
import com.movieapp.tv.ui.theme.SurfaceSecondary

/** A two-button question. Focus starts on the cancel button, so a stray OK press does nothing harmful. */
@Composable
fun ConfirmDialog(
  title: String,
  message: String,
  cancelLabel: String,
  confirmLabel: String,
  onCancel: () -> Unit,
  onConfirm: () -> Unit,
) {
  val cancelFocus = remember { FocusRequester() }
  Dialog(onDismissRequest = onCancel) {
    Column(
      Modifier.widthIn(min = 320.dp, max = 480.dp).background(SurfaceSecondary, RoundedCornerShape(16.dp)).padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
      Text(message, fontSize = 14.sp, color = Muted)
      Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TvButton(onClick = onCancel, label = cancelLabel, variant = ButtonVariant.SECONDARY, modifier = Modifier.focusRequester(cancelFocus))
        TvButton(onClick = onConfirm, label = confirmLabel, variant = ButtonVariant.PRIMARY)
      }
    }
  }
  LaunchedEffect(Unit) { cancelFocus.requestFocusIfAttached() }
}
