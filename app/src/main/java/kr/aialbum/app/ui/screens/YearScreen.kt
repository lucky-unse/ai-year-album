package kr.aialbum.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kr.aialbum.app.AlbumViewModel
import kr.aialbum.app.domain.AccessLevel
import kr.aialbum.app.ui.AlbumState
import kr.aialbum.app.ui.components.AppCard
import kr.aialbum.app.ui.components.Pill
import kr.aialbum.app.ui.components.PrimaryButton
import kr.aialbum.app.ui.components.QuietButton
import kr.aialbum.app.ui.theme.Blue
import kr.aialbum.app.ui.theme.Ink
import kr.aialbum.app.ui.theme.Ink2
import kr.aialbum.app.ui.theme.Ink3

@Composable
fun YearScreen(state: AlbumState, vm: AlbumViewModel) {
    val permissions = remember {
        when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    var seedAfterGrant by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        vm.refresh()
        if (seedAfterGrant) {
            seedAfterGrant = false
            vm.seedSamples()
        }
    }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(40),
    ) { uris -> vm.onManualPicked(uris) }

    fun askPermission(thenSeed: Boolean) {
        seedAfterGrant = thenSeed
        permissionLauncher.launch(permissions)
    }

    Column(
        Modifier
            .fillMaxSize()
            .testTag("step-year")
            .padding(horizontal = 20.dp),
    ) {
        Text("올해의 순간을", style = MaterialTheme.typography.headlineLarge, color = Ink)
        Text("한 권으로", style = MaterialTheme.typography.headlineLarge, color = Blue)
        Spacer(Modifier.height(8.dp))
        Text(
            "갤러리에서 좋은 사진만 골라,\n1월부터 12월까지 포토북으로 묶어요.\n분석은 이 폰 안에서만 해요.",
            style = MaterialTheme.typography.bodyMedium,
            color = Ink2,
        )
        Spacer(Modifier.height(12.dp))
        Pill("사진 업로드 없음", filled = true)
        Spacer(Modifier.height(16.dp))

        if (state.access == AccessLevel.NONE || state.access == AccessLevel.UNKNOWN) {
            AppCard {
                Text("사진 접근이 필요해요", style = MaterialTheme.typography.titleMedium, color = Ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "연도별로 장수를 세려면 갤러리 권한이 필요해요. 원본은 기기를 벗어나지 않아요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink2,
                )
                Spacer(Modifier.height(14.dp))
                PrimaryButton(text = "사진 접근 허용", onClick = { askPermission(false) })
            }
            Spacer(Modifier.height(12.dp))
        } else if (state.access == AccessLevel.PARTIAL) {
            AppCard {
                Text("일부 사진만 접근할 수 있어요", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "전체 연도를 보려면 접근 권한을 ‘모두 허용’으로 바꿔 주세요. 고른 사진만으로도 책을 만들 수 있어요.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink2,
                )
                Spacer(Modifier.height(12.dp))
                QuietButton(text = "사진 더 허용하기", onClick = { askPermission(false) })
            }
            Spacer(Modifier.height(12.dp))
        }

        when {
            state.yearsLoading -> {
                Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = Blue)
                }
            }
            state.years.isEmpty() && state.access != AccessLevel.NONE && state.access != AccessLevel.UNKNOWN -> {
                AppCard {
                    Text("보여줄 사진이 아직 없어요", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "갤러리가 비어 있거나, 날짜가 없는 사진만 있을 수 있어요. 샘플로 흐름을 먼저 볼 수 있어요.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink2,
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = true),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.years, key = { it.year }) { year ->
                        val title = if (year.year == 0) "날짜를 알 수 없는 사진" else "${year.year}년"
                        AppCard(onClick = { vm.selectYear(year.year) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleLarge, color = Ink)
                                    Text("${year.count}장", style = MaterialTheme.typography.bodyMedium, color = Ink2)
                                }
                                Text("›", style = MaterialTheme.typography.headlineMedium, color = Ink3)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
            }
        }
        if (state.years.isEmpty()) Spacer(Modifier.weight(1f))
        QuietButton(
            text = "사진을 직접 고를래요",
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        Spacer(Modifier.height(8.dp))
        QuietButton(
            text = if (state.seeding) "샘플 사진을 넣는 중" else "체험용 샘플 사진 넣기",
            enabled = !state.seeding,
            onClick = {
                if (state.access == AccessLevel.NONE || state.access == AccessLevel.UNKNOWN) {
                    askPermission(true)
                } else {
                    vm.seedSamples()
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "샘플은 DCIM/AiAlbum에 저장돼요.\n스캔 체험용이며 서버로 보내지 않아요.",
            style = MaterialTheme.typography.bodySmall,
            color = Ink3,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}
