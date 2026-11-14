package com.ss2ux.audioconverter

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ConverterScreen()
                }
            }
        }
    }
}

data class AudioItem(
    val document: DocumentFile,
    val name: String,
    val sizeBytes: Long,
    var status: ConvertStatus = ConvertStatus.PENDING
)

enum class ConvertStatus {
    PENDING, CONVERTING, SUCCESS, FAILED, SKIPPED
}

@Composable
fun ConverterScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var treeUri by remember { mutableStateOf<Uri?>(null) }
    var folderName by remember { mutableStateOf<String?>(null) }
    val items = remember { mutableStateListOf<AudioItem>() }
    var isScanning by remember { mutableStateOf(false) }
    var isConverting by remember { mutableStateOf(false) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var overallProgress by remember { mutableFloatStateOf(0f) }
    var convertJob by remember { mutableStateOf<Job?>(null) }
    var successCount by remember { mutableIntStateOf(0) }
    var failCount by remember { mutableIntStateOf(0) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            // persist permission
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) { }

            treeUri = uri
            folderName = DocumentFile.fromTreeUri(context, uri)?.name ?: "선택된 폴더"
            items.clear()
            isScanning = true
            scope.launch {
                val found = withContext(Dispatchers.IO) {
                    scanAudioFiles(context, uri)
                }
                items.clear()
                items.addAll(found)
                isScanning = false
                if (found.isEmpty()) {
                    Toast.makeText(context, "WAV / FLAC 파일이 없습니다.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "WAV / FLAC → MP3",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "320 kbps · 안정성 우선 · 성공 시 원본 삭제",
            fontSize = 13.sp,
            color = Color.Gray,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        // 폴더 선택
        OutlinedButton(
            onClick = { if (!isConverting) folderPicker.launch(null) },
            enabled = !isConverting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = folderName ?: "변환할 폴더 선택",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isScanning) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.size(10.dp))
                Text("스캔 중…", color = Color.LightGray)
            }
        }

        // 파일 목록
        if (items.isNotEmpty()) {
            Text(
                text = "감지된 파일 ${items.size}개",
                fontSize = 14.sp,
                color = Color.LightGray,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E1E), RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                itemsIndexed(items) { index, item ->
                    FileRow(item, isActive = isConverting && currentIndex == index)
                }
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        // 진행률
        if (isConverting || overallProgress > 0f) {
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { overallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            )
            Text(
                text = if (isConverting) {
                    "변환 중… ${currentIndex + 1}/${items.size}  (성공 $successCount / 실패 $failCount)"
                } else {
                    "완료 — 성공 $successCount / 실패 $failCount"
                },
                fontSize = 13.sp,
                color = Color.LightGray,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 변환 버튼
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    if (items.isEmpty()) {
                        Toast.makeText(context, "먼저 폴더를 선택하세요.", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (isConverting) return@Button

                    isConverting = true
                    successCount = 0
                    failCount = 0
                    overallProgress = 0f
                    currentIndex = -1

                    convertJob = scope.launch {
                        convertAll(
                            context = context,
                            treeUri = treeUri!!,
                            items = items,
                            onProgress = { idx, progress ->
                                currentIndex = idx
                                overallProgress = progress
                            },
                            onItemDone = { idx, status ->
                                items[idx] = items[idx].copy(status = status)
                                if (status == ConvertStatus.SUCCESS) successCount++
                                else if (status == ConvertStatus.FAILED) failCount++
                            }
                        )
                        isConverting = false
                        currentIndex = -1
                        overallProgress = 1f
                        Toast.makeText(
                            context,
                            "변환 완료 — 성공 $successCount, 실패 $failCount",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                enabled = !isConverting && items.isNotEmpty(),
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.size(6.dp))
                Text("변환 시작")
            }

            if (isConverting) {
                OutlinedButton(
                    onClick = {
                        convertJob?.cancel()
                        isConverting = false
                        Toast.makeText(context, "변환이 중단되었습니다.", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(0.6f)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("중단")
                }
            }
        }
    }
}

@Composable
fun FileRow(item: AudioItem, isActive: Boolean) {
    val statusColor = when (item.status) {
        ConvertStatus.SUCCESS -> Color(0xFF4CAF50)
        ConvertStatus.FAILED -> Color(0xFFEF5350)
        ConvertStatus.CONVERTING -> Color(0xFF42A5F5)
        ConvertStatus.SKIPPED -> Color.Gray
        else -> Color.White
    }
    val statusIcon = when (item.status) {
        ConvertStatus.SUCCESS -> Icons.Default.CheckCircle
        ConvertStatus.FAILED -> Icons.Default.Error
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = if (isActive) Color(0xFF42A5F5) else Color.White,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatSize(item.sizeBytes),
                color = Color.Gray,
                fontSize = 11.sp
            )
        }
        if (statusIcon != null) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(20.dp)
            )
        } else if (isActive) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF42A5F5)
            )
        }
    }
}

private fun formatSize(bytes: Long): String {
    return when {
        bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
        bytes >= 1_000 -> "%.0f KB".format(bytes / 1_000.0)
        else -> "$bytes B"
    }
}

/** 폴더 재귀 스캔: .wav / .flac 만 수집 */
private fun scanAudioFiles(context: Context, treeUri: Uri): List<AudioItem> {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
    val result = mutableListOf<AudioItem>()

    fun walk(dir: DocumentFile) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                walk(child)
            } else if (child.isFile) {
                val name = child.name ?: continue
                val lower = name.lowercase()
                if (lower.endsWith(".wav") || lower.endsWith(".flac")) {
                    result.add(
                        AudioItem(
                            document = child,
                            name = name,
                            sizeBytes = child.length()
                        )
                    )
                }
            }
        }
    }
    walk(root)
    return result.sortedBy { it.name.lowercase() }
}

/**
 * 순차 변환 (안정성 우선).
 * 성공 시에만 원본 삭제. 실패/중단 시 원본 유지.
 */
private suspend fun convertAll(
    context: Context,
    treeUri: Uri,
    items: List<AudioItem>,
    onProgress: (Int, Float) -> Unit,
    onItemDone: (Int, ConvertStatus) -> Unit
) {
    val total = items.size
    if (total == 0) return

    val cacheDir = context.cacheDir
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return

    for (i in items.indices) {
        if (!kotlinx.coroutines.currentCoroutineContext().isActive) break

        onProgress(i, i.toFloat() / total)
        onItemDone(i, ConvertStatus.CONVERTING)

        val item = items[i]
        val status = withContext(Dispatchers.IO) {
            convertOne(context, root, item, cacheDir)
        }
        onItemDone(i, status)
        onProgress(i, (i + 1).toFloat() / total)
    }
}

/**
 * 한 파일 변환 로직.
 * 1) SAF → 캐시 임시 파일로 복사
 * 2) FFmpeg로 320kbps MP3 생성
 * 3) 결과 검증 (파일 존재 + 크기 > 0)
 * 4) 같은 폴더에 .mp3 쓰기
 * 5) 성공이면 원본 삭제
 */
private fun convertOne(
    context: Context,
    root: DocumentFile,
    item: AudioItem,
    cacheDir: File
): ConvertStatus {
    val srcDoc = item.document
    val srcName = item.name
    val baseName = srcName.substringBeforeLast('.')
    val outName = "$baseName.mp3"

    val tempIn = File(cacheDir, "in_${System.currentTimeMillis()}_$srcName")
    val tempOut = File(cacheDir, "out_${System.currentTimeMillis()}.mp3")

    try {
        // 1. 입력 파일을 캐시로 복사
        context.contentResolver.openInputStream(srcDoc.uri)?.use { input ->
            FileOutputStream(tempIn).use { output ->
                input.copyTo(output)
            }
        } ?: return ConvertStatus.FAILED

        if (!tempIn.exists() || tempIn.length() == 0L) {
            return ConvertStatus.FAILED
        }

        // 2. FFmpeg 변환 (320 kbps CBR, 스테레오, 44.1kHz 유지 시도)
        // -y : overwrite, -b:a 320k, 품질 우선
        val cmd = "-y -i \"${tempIn.absolutePath}\" -codec:a libmp3lame -b:a 320k -ar 44100 -ac 2 \"${tempOut.absolutePath}\""
        val session = FFmpegKit.execute(cmd)

        if (!ReturnCode.isSuccess(session.returnCode)) {
            // 실패 시 로그 남기고 원본 유지
            return ConvertStatus.FAILED
        }

        // 3. 결과 검증
        if (!tempOut.exists() || tempOut.length() < 1024) { // 최소 1KB 이상
            return ConvertStatus.FAILED
        }

        // 4. 출력 DocumentFile 생성 (같은 부모 폴더)
        val parent = srcDoc.parentFile ?: root
        // 기존 같은 이름 mp3가 있으면 삭제 후 재생성
        parent.findFile(outName)?.delete()

        val outDoc = parent.createFile("audio/mpeg", outName)
            ?: return ConvertStatus.FAILED

        context.contentResolver.openOutputStream(outDoc.uri)?.use { output ->
            tempOut.inputStream().use { input ->
                input.copyTo(output)
            }
        } ?: return ConvertStatus.FAILED

        // 출력 파일 크기 재확인
        if (outDoc.length() < 1024) {
            outDoc.delete()
            return ConvertStatus.FAILED
        }

        // 5. 완벽하게 성공했을 때만 원본 삭제
        val deleted = srcDoc.delete()
        if (!deleted) {
            // 원본 삭제 실패해도 mp3는 남김 (성공으로 간주하되 원본 유지)
            // 사용자 요청: 문제 생겼을 시 놔둘 것 → 원본 삭제 실패도 문제로 보고 FAILED로 처리하지 않고 SUCCESS 유지
        }

        return ConvertStatus.SUCCESS
    } catch (e: Exception) {
        e.printStackTrace()
        return ConvertStatus.FAILED
    } finally {
        // 임시 파일 정리
        tempIn.delete()
        tempOut.delete()
    }
}
