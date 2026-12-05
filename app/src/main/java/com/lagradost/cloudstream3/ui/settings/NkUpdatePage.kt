package com.lagradost.cloudstream3.ui.settings

import android.text.format.Formatter.formatFileSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.utils.parseMarkdown
import com.lagradost.cloudstream4.viewmodels.GithubAction
import com.lagradost.cloudstream4.viewmodels.GithubFile
import com.lagradost.cloudstream4.viewmodels.GithubUpdateDialogState

private val jakarta = FontFamily(
    Font(R.font.plus_jakarta_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_extrabold, FontWeight.ExtraBold),
)

private class NkUpdateColors(
    val ink: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val accent: Color,
)

@Composable
private fun nkUpdateColors() = NkUpdateColors(
    ink = colorResource(R.color.nk_ink),
    surface = colorResource(R.color.nk_surface),
    surface2 = colorResource(R.color.nk_surface_2),
    text = colorResource(R.color.nk_text),
    text2 = colorResource(R.color.nk_text_2),
    text3 = colorResource(R.color.nk_text_3),
    accent = colorResource(R.color.nk_accent),
)

/**
 * Nonton Indo: full-screen app update page, laid out like a phone's software update screen:
 * a big title up top, the details in the middle and one large action at the bottom.
 * Covers every step: checking, up to date, update found, downloading and errors.
 * When the download finishes [ApkUpdater] hands the APK straight to the system installer.
 *
 * [file] is the release being offered or downloaded, null while checking.
 */
@Composable
fun NkUpdatePage(
    state: GithubUpdateDialogState,
    file: GithubFile?,
    currentVersion: String,
    onAction: (GithubAction) -> Unit,
) {
    val c = nkUpdateColors()
    val downloading = state is GithubUpdateDialogState.DownloadProgress
    val dismiss = { onAction(GithubAction.Dismiss) }

    Dialog(
        onDismissRequest = { if (!downloading) dismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = !downloading,
            decorFitsSystemWindows = false,
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.ink)
                .systemBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            val subtitle = when (state) {
                GithubUpdateDialogState.Loading -> stringResource(R.string.nk_update_checking)
                GithubUpdateDialogState.NoUpdateFound -> stringResource(R.string.nk_update_latest)
                is GithubUpdateDialogState.Error -> stringResource(
                    if (file != null) R.string.nk_update_download_failed else R.string.nk_update_check_failed
                )

                else -> stringResource(R.string.nk_update_available)
            }

            // Large title in the top part of the screen, like One UI
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nk_update_title),
                        color = c.text,
                        fontFamily = jakarta,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        color = c.text2,
                        fontFamily = jakarta,
                        fontSize = 15.sp,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                when (state) {
                    GithubUpdateDialogState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = c.accent, trackColor = c.surface2)
                        }
                    }

                    GithubUpdateDialogState.NoUpdateFound -> {
                        AppCard(c, currentVersion, stringResource(R.string.nk_update_latest_card))
                    }

                    is GithubUpdateDialogState.Error -> {
                        Card(c) {
                            Text(
                                text = stringResource(R.string.nk_update_error_hint),
                                color = c.text,
                                fontFamily = jakarta,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                            )
                            // One line of the technical reason, for bug reports
                            state.error.message?.lineSequence()?.firstOrNull()?.let { reason ->
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = reason,
                                    color = c.text3,
                                    fontFamily = jakarta,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                        }
                    }

                    else -> if (file != null) {
                        val newVersion = file.tagName.removePrefix("v")
                        val context = LocalContext.current
                        AppCard(
                            c, newVersion,
                            file.size?.let {
                                stringResource(R.string.nk_update_meta, formatFileSize(context, it), currentVersion)
                            } ?: stringResource(R.string.nk_update_version, newVersion)
                        )
                        Spacer(Modifier.height(12.dp))
                        // What's new: the GitHub release notes
                        Card(c) {
                            Text(
                                text = stringResource(R.string.nk_update_whats_new),
                                color = c.text,
                                fontFamily = jakarta,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            val notes = file.changeLog.trim()
                            Text(
                                text = if (notes.isEmpty()) {
                                    AnnotatedString(stringResource(R.string.nk_update_no_notes))
                                } else {
                                    parseMarkdown(notes)
                                },
                                color = c.text2,
                                fontFamily = jakarta,
                                fontSize = 14.sp,
                                lineHeight = 21.sp,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.nk_update_install_hint),
                            color = c.text3,
                            fontFamily = jakarta,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // Bottom: one big action, or the download progress
            Column(modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)) {
                when (state) {
                    GithubUpdateDialogState.Loading -> {
                        QuietButton(c, stringResource(R.string.cancel), dismiss)
                    }

                    GithubUpdateDialogState.NoUpdateFound -> {
                        BigButton(c, stringResource(R.string.ok), dismiss)
                    }

                    is GithubUpdateDialogState.Error -> {
                        BigButton(c, stringResource(R.string.nk_update_retry)) {
                            if (file != null) onAction(GithubAction.Update(file))
                            else onAction(GithubAction.SearchForUpdate)
                        }
                        Spacer(Modifier.height(6.dp))
                        QuietButton(c, stringResource(R.string.nk_update_close), dismiss)
                    }

                    is GithubUpdateDialogState.DownloadProgress -> {
                        DownloadProgress(c, state, file)
                        Spacer(Modifier.height(10.dp))
                        QuietButton(c, stringResource(R.string.cancel), dismiss)
                    }

                    is GithubUpdateDialogState.UpdateFound -> {
                        BigButton(c, stringResource(R.string.nk_update_download_install)) {
                            onAction(GithubAction.Update(state.file))
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = dismiss) {
                                ButtonLabel(c, stringResource(R.string.nk_update_later))
                            }
                            TextButton(onClick = {
                                onAction(GithubAction.SkipUpdate(state.file))
                                dismiss()
                            }) {
                                ButtonLabel(c, stringResource(R.string.nk_update_skip))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(c: NkUpdateColors, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.surface)
            .padding(18.dp),
        content = content
    )
}

/** Logo, "Nonton Indo X.Y.Z" and one line under it */
@Composable
private fun AppCard(c: NkUpdateColors, version: String, line: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.surface)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.nk_logo_mark),
            contentDescription = null,
            modifier = Modifier.size(52.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = "${stringResource(R.string.app_name)} $version",
                color = c.text,
                fontFamily = jakarta,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = line,
                color = c.text2,
                fontFamily = jakarta,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun DownloadProgress(
    c: NkUpdateColors,
    progress: GithubUpdateDialogState.DownloadProgress,
    file: GithubFile?,
) {
    val context = LocalContext.current
    val total = progress.total ?: file?.size
    val fraction = total?.takeIf { it > 0 }?.let {
        (progress.progress.toFloat() / it.toFloat()).coerceIn(0f, 1f)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.nk_update_downloading),
            color = c.text,
            fontFamily = jakarta,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f)
        )
        if (fraction != null) {
            // Round down so it never shows 100% before the installer opens
            Text(
                text = "${(fraction * 100f).toInt()}%",
                color = c.accent,
                fontFamily = jakarta,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    val barModifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .clip(RoundedCornerShape(4.dp))
    if (fraction != null) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = barModifier,
            color = c.accent,
            trackColor = c.surface2,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    } else {
        LinearProgressIndicator(
            modifier = barModifier,
            color = c.accent,
            trackColor = c.surface2,
            gapSize = 0.dp,
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        text = if (total != null) {
            stringResource(
                R.string.nk_update_progress,
                formatFileSize(context, progress.progress),
                formatFileSize(context, total)
            )
        } else {
            formatFileSize(context, progress.progress)
        },
        color = c.text2,
        fontFamily = jakarta,
        fontSize = 13.sp,
    )
}

@Composable
private fun BigButton(c: NkUpdateColors, label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(27.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.text)
    ) {
        Text(text = label, fontFamily = jakarta, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun QuietButton(c: NkUpdateColors, label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        ButtonLabel(c, label)
    }
}

@Composable
private fun ButtonLabel(c: NkUpdateColors, label: String) {
    Text(text = label, color = c.text2, fontFamily = jakarta, fontWeight = FontWeight.Medium)
}
