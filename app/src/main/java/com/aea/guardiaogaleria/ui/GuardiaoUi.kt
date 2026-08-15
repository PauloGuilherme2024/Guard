package com.aea.guardiaogaleria.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aea.guardiaogaleria.data.DashboardSummary
import com.aea.guardiaogaleria.data.QuarantineRecordEntity
import com.aea.guardiaogaleria.data.SafetyLevel
import com.aea.guardiaogaleria.data.ScannedFileEntity
import java.text.DateFormat
import java.util.Date

private val GuardiaoColors = lightColorScheme(
    primary = Color(0xFF2557D6),
    secondary = Color(0xFF2D6A4F),
    background = Color(0xFFF7F9FC),
    surface = Color.White,
    error = Color(0xFFB3261E)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardiaoRoot(viewModel: MainViewModel, chooseSource: () -> Unit, chooseTrash: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let { snack.showSnackbar(it); viewModel.clearMessage() }
    }
    MaterialTheme(colorScheme = GuardiaoColors) {
        Scaffold(
            snackbarHost = { SnackbarHost(snack) },
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("Guardião da Galeria", fontWeight = FontWeight.Bold)
                        Text(
                            if (state.simulation) "SIMULAÇÃO ATIVA — nada será movimentado" else "Modo de movimentação manual",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.simulation) Color(0xFF8A4B00) else Color(0xFF2D6A4F)
                        )
                    }
                })
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (state.screen) {
                    Screen.HOME -> HomeScreen(state, viewModel)
                    Screen.RESULTS -> ResultsScreen(state, viewModel)
                    Screen.FOLDERS -> FoldersScreen(state, viewModel, chooseSource, chooseTrash)
                    Screen.TRASH, Screen.RECOVERY -> RecoveryScreen(state, viewModel)
                    Screen.HISTORY -> HistoryScreen(state, viewModel)
                    Screen.SETTINGS -> SettingsScreen(state, viewModel, chooseSource, chooseTrash)
                }
                if (state.scanning) ScanOverlay(state.progress, state.progressName)
            }
        }
    }
}

@Composable
private fun HomeScreen(state: MainUiState, vm: MainViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE9EFFF))) {
                Column(Modifier.padding(18.dp)) {
                    Text("Limpeza segura, sempre sob seu controle", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("O aplicativo analisa localmente, protege itens sensíveis e nunca oferece exclusão automática.")
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = vm::scan, modifier = Modifier.fillMaxWidth()) { Text("Analisar galeria") }
                }
            }
        }
        item { SummaryGrid(state.summary) }
        item { MenuButton("Resultados da análise") { vm.navigate(Screen.RESULTS) } }
        item { MenuButton("Pastas monitoradas") { vm.navigate(Screen.FOLDERS) } }
        item { MenuButton("Lixo / Quarentena") { vm.navigate(Screen.TRASH) } }
        item { MenuButton("Recuperação") { vm.navigate(Screen.RECOVERY) } }
        item { MenuButton("Histórico") { vm.navigate(Screen.HISTORY) } }
        item { MenuButton("Configurações") { vm.navigate(Screen.SETTINGS) } }
    }
}

@Composable
private fun SummaryGrid(summary: DashboardSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Arquivos", summary.totalFiles.toString(), Modifier.weight(1f))
            SummaryCard("Analisado", bytes(summary.totalBytes), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Duplicados", summary.duplicates.toString(), Modifier.weight(1f))
            SummaryCard("Screenshots", summary.screenshots.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Protegidos", summary.personalPhotos.toString(), Modifier.weight(1f))
            SummaryCard("Potencial", bytes(summary.candidateBytes), Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ResultsScreen(state: MainUiState, vm: MainViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        BackHeader("Análise concluída", vm)
        OutlinedTextField(
            value = state.query,
            onValueChange = vm::setQuery,
            label = { Text("Busca inteligente") },
            placeholder = { Text("Ex.: comprovantes com mais de 6 meses") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text("${state.filteredFiles.size} item(ns) • selecione somente o que deseja revisar no Lixo")
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.filteredFiles, key = { it.uri }) { FileRow(it) { checked -> vm.select(it, checked) } }
        }
        Button(onClick = vm::sendSelectedToTrash, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.simulation) "Simular envio dos selecionados" else "Enviar selecionados ao Lixo")
        }
    }
}

@Composable
private fun FileRow(file: ScannedFileEntity, onChecked: (Boolean) -> Unit) {
    val color = when (file.safetyLevel) {
        SafetyLevel.PROTEGIDO -> Color(0xFFFFE8E6)
        SafetyLevel.REVISAR -> Color(0xFFFFF3D6)
        SafetyLevel.CANDIDATO -> Color(0xFFE3F5EA)
    }
    Card(colors = CardDefaults.cardColors(containerColor = color)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = file.selected,
                onCheckedChange = onChecked,
                enabled = file.safetyLevel != SafetyLevel.PROTEGIDO
            )
            Column(Modifier.weight(1f)) {
                Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${file.safetyLevel.name} • ${categoryName(file.category.name)} • ${bytes(file.size)}", style = MaterialTheme.typography.labelMedium)
                if (file.videoDurationMs != null) {
                    Text("${file.videoWidth ?: 0}×${file.videoHeight ?: 0} • ${file.videoDurationMs / 1000}s", style = MaterialTheme.typography.labelSmall)
                }
                Text(file.reason, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FoldersScreen(state: MainUiState, vm: MainViewModel, chooseSource: () -> Unit, chooseTrash: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader("Pastas monitoradas", vm)
        FolderCard("Pasta para análise", state.sourceTree, "Escolher pasta", chooseSource)
        FolderCard("Lixo / Quarentena externa", state.trashTree, "Escolher pasta Lixo", chooseTrash)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F5EA))) {
            Text(
                "A pasta Lixo deve ser real e externa ao aplicativo. Assim, os arquivos permanecem acessíveis mesmo se o app for desinstalado.",
                modifier = Modifier.padding(14.dp)
            )
        }
        Button(onClick = vm::scan, modifier = Modifier.fillMaxWidth()) { Text("Analisar agora") }
    }
}

@Composable
private fun FolderCard(title: String, uri: Uri?, button: String, action: () -> Unit) {
    Card {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(uri?.lastPathSegment ?: "Ainda não selecionada", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = action) { Text(button) }
        }
    }
}

@Composable
private fun RecoveryScreen(state: MainUiState, vm: MainViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        BackHeader("Recuperação", vm)
        Text("${state.quarantine.size} arquivo(s) no Lixo. Não existe botão de exclusão neste aplicativo.")
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.quarantine, key = { it.id }) { record ->
                QuarantineRow(record) { vm.recover(record) }
            }
        }
    }
}

@Composable
private fun QuarantineRow(record: QuarantineRecordEntity, recover: () -> Unit) {
    Card {
        Column(Modifier.padding(14.dp)) {
            Text(record.originalName, fontWeight = FontWeight.Bold)
            Text("Origem: ${record.originalRelativePath}", style = MaterialTheme.typography.bodySmall)
            Text("Motivo: ${record.reason}", style = MaterialTheme.typography.bodySmall)
            Text("Movido em ${date(record.movedAt)} • ${bytes(record.size)}", style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            Button(onClick = recover) { Text("Recuperar") }
        }
    }
}

@Composable
private fun HistoryScreen(state: MainUiState, vm: MainViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        BackHeader("Histórico", vm)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.history, key = { it.id }) { item ->
                Card {
                    Column(Modifier.padding(14.dp)) {
                        Text(item.originalName, fontWeight = FontWeight.Bold)
                        Text("${item.status} • ${date(item.movedAt)} • ${bytes(item.size)}")
                        Text(item.reason, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(state: MainUiState, vm: MainViewModel, chooseSource: () -> Unit, chooseTrash: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader("Configurações", vm)
        Card {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Modo Simulação", fontWeight = FontWeight.Bold)
                    Text("Ativado por padrão. Analisa e calcula, mas não movimenta arquivos.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = state.simulation, onCheckedChange = vm::setSimulation)
            }
        }
        FolderCard("Pasta monitorada", state.sourceTree, "Alterar", chooseSource)
        FolderCard("Pasta Lixo", state.trashTree, "Alterar", chooseTrash)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8E6))) {
            Text("Regra permanente: este aplicativo não possui Excluir nem Esvaziar Lixo.", Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BackHeader(title: String, vm: MainViewModel) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { vm.navigate(Screen.HOME) }) { Text("Voltar") }
        Text(title, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun MenuButton(label: String, action: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = action)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.SemiBold)
            Text("›")
        }
    }
}

@Composable
private fun ScanOverlay(progress: Int, name: String) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f)),
        contentAlignment = Alignment.Center
    ) {
        Card(Modifier.padding(28.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(progress = { progress / 100f }, modifier = Modifier.size(58.dp))
                Spacer(Modifier.height(12.dp))
                Text("Analisando localmente… $progress%", fontWeight = FontWeight.Bold)
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Nenhum arquivo será excluído", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun bytes(value: Long): String = when {
    value >= 1024L * 1024 * 1024 -> "%.2f GB".format(value / (1024.0 * 1024 * 1024))
    value >= 1024L * 1024 -> "%.1f MB".format(value / (1024.0 * 1024))
    value >= 1024L -> "%.1f KB".format(value / 1024.0)
    else -> "$value B"
}

private fun date(value: Long): String = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(value))
private fun categoryName(value: String) = value.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
