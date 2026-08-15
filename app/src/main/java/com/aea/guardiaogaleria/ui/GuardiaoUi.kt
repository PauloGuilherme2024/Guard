package com.aea.guardiaogaleria.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aea.guardiaogaleria.data.DashboardSummary
import com.aea.guardiaogaleria.data.FileCategory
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
fun GuardiaoRoot(viewModel: MainViewModel, chooseSource: () -> Unit, chooseTrash: () -> Unit, chooseLogs: () -> Unit) {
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
                    Screen.DETAIL -> DetailScreen(state, viewModel)
                    Screen.FOLDERS -> FoldersScreen(state, viewModel, chooseSource, chooseTrash, chooseLogs)
                    Screen.TRASH, Screen.RECOVERY -> RecoveryScreen(state, viewModel)
                    Screen.HISTORY -> HistoryScreen(state, viewModel)
                    Screen.SETTINGS -> SettingsScreen(state, viewModel, chooseSource, chooseTrash, chooseLogs)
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
        item { SummaryGrid(state.summary, vm) }
        item { MenuButton("Resultados da análise") { vm.navigate(Screen.RESULTS) } }
        item { MenuButton("Pastas monitoradas") { vm.navigate(Screen.FOLDERS) } }
        item { MenuButton("Lixo / Quarentena") { vm.navigate(Screen.TRASH) } }
        item { MenuButton("Recuperação") { vm.navigate(Screen.RECOVERY) } }
        item { MenuButton("Histórico") { vm.navigate(Screen.HISTORY) } }
        item { MenuButton("Configurações") { vm.navigate(Screen.SETTINGS) } }
    }
}

@Composable
private fun SummaryGrid(summary: DashboardSummary, vm: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Todos os arquivos", summary.totalFiles.toString(), Modifier.weight(1f)) { vm.clearFilters(); vm.navigate(Screen.RESULTS) }
            SummaryCard("Espaço analisado", bytes(summary.totalBytes), Modifier.weight(1f)) { vm.clearFilters(); vm.navigate(Screen.RESULTS) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Duplicados", summary.duplicates.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.DUPLICADO) }
            SummaryCard("Screenshots", summary.screenshots.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.SCREENSHOT) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Fotos semelhantes", summary.similarPhotos.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.FOTO_SEMELHANTE) }
            SummaryCard("Fotos possivelmente ruins", summary.badPhotos.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.FOTO_RUIM) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Vídeos grandes", summary.largeVideos.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.VIDEO_GRANDE) }
            SummaryCard("Guias fiscais", summary.taxGuides.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.GUIA) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Comprovantes", summary.receipts.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.COMPROVANTE) }
            SummaryCard("Protegidos", summary.protectedFiles.toString(), Modifier.weight(1f)) { vm.openSafety(SafetyLevel.PROTEGIDO) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("Não classificados", summary.unclassified.toString(), Modifier.weight(1f)) { vm.openCategory(FileCategory.NAO_CLASSIFICADO) }
            SummaryCard("Espaço candidato", bytes(summary.candidateBytes), Modifier.weight(1f)) { vm.openSafety(SafetyLevel.CANDIDATO) }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("Toque para investigar ›", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ResultsScreen(state: MainUiState, vm: MainViewModel) {
    val listState = rememberLazyListState(state.listScrollIndex, state.listScrollOffset)
    DisposableEffect(listState) {
        onDispose { vm.saveListPosition(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        BackHeader("Investigação dos arquivos", vm)
        OutlinedTextField(
            value = state.query,
            onValueChange = vm::setQuery,
            label = { Text("Busca inteligente") },
            placeholder = { Text("Ex.: comprovantes com mais de 6 meses") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = vm::toggleFilters) {
                Text("Filtros${if (state.filter.activeCount > 0) " (${state.filter.activeCount})" else ""}")
            }
            OutlinedButton(onClick = { vm.selectAllFiltered(true) }) { Text("Selecionar visíveis") }
            OutlinedButton(onClick = { vm.selectAllFiltered(false) }) { Text("Desmarcar visíveis") }
            OutlinedButton(onClick = vm::clearFilters) { Text("Limpar filtros") }
        }
        if (state.filtersExpanded) {
            Spacer(Modifier.height(8.dp))
            FilterPanel(state.filter, vm::setFilter)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${state.filteredFiles.size} item(ns) encontrados • ${state.filteredFiles.count { it.selected }} selecionado(s)",
            fontWeight = FontWeight.SemiBold
        )
        Text("Toque no arquivo para abrir a ficha, visualizar e entender a decisão.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.filteredFiles, key = { it.uri }) { file ->
                FileRow(file, onChecked = { checked -> vm.select(file, checked) }, onOpen = { vm.openDetail(file.uri) })
            }
        }
        Button(onClick = vm::sendSelectedToTrash, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.simulation) "Simular envio dos selecionados" else "Enviar selecionados ao Lixo")
        }
    }
}

@Composable
private fun FilterPanel(filter: AnalysisFilter, update: (AnalysisFilter) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F4FF))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Filtros combináveis", fontWeight = FontWeight.Bold)
            Text("Tipo de arquivo", style = MaterialTheme.typography.labelMedium)
            ChipRow {
                FileKind.entries.forEach { kind ->
                    FilterChip(
                        selected = filter.kind == kind,
                        onClick = { update(filter.copy(kind = kind)) },
                        label = { Text(kindLabel(kind)) }
                    )
                }
            }
            Text("Classificação detectada", style = MaterialTheme.typography.labelMedium)
            ChipRow {
                FileCategory.entries.forEach { category ->
                    FilterChip(
                        selected = category in filter.categories,
                        onClick = {
                            val values = filter.categories.toMutableSet().apply {
                                if (!add(category)) remove(category)
                            }
                            update(filter.copy(categories = values))
                        },
                        label = { Text(categoryName(category.name)) }
                    )
                }
            }
            Text("Nível de segurança", style = MaterialTheme.typography.labelMedium)
            ChipRow {
                SafetyLevel.entries.forEach { level ->
                    FilterChip(
                        selected = level in filter.levels,
                        onClick = {
                            val values = filter.levels.toMutableSet().apply { if (!add(level)) remove(level) }
                            update(filter.copy(levels = values))
                        },
                        label = { Text(level.name) }
                    )
                }
            }
            Text("Tamanho mínimo rápido", style = MaterialTheme.typography.labelMedium)
            ChipRow {
                listOf(null to "Qualquer", 100L to "100 MB+", 500L to "500 MB+", 1024L to "1 GB+", 2048L to "2 GB+").forEach { (value, label) ->
                    FilterChip(
                        selected = filter.minimumMb == value,
                        onClick = { update(filter.copy(minimumMb = value)) },
                        label = { Text(label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter.minimumMb?.toString().orEmpty(),
                    onValueChange = { update(filter.copy(minimumMb = it.filter(Char::isDigit).toLongOrNull())) },
                    label = { Text("Mínimo MB") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = filter.maximumMb?.toString().orEmpty(),
                    onValueChange = { update(filter.copy(maximumMb = it.filter(Char::isDigit).toLongOrNull())) },
                    label = { Text("Máximo MB") },
                    modifier = Modifier.weight(1f)
                )
            }
            Text("Idade mínima", style = MaterialTheme.typography.labelMedium)
            ChipRow {
                listOf(null to "Qualquer", 30 to "30 dias+", 90 to "90 dias+", 180 to "6 meses+", 365 to "1 ano+").forEach { (value, label) ->
                    FilterChip(
                        selected = filter.olderThanDays == value,
                        onClick = { update(filter.copy(olderThanDays = value)) },
                        label = { Text(label) }
                    )
                }
            }
            OutlinedTextField(
                value = filter.extensionContains,
                onValueChange = { update(filter.copy(extensionContains = it)) },
                label = { Text("Extensões") },
                placeholder = { Text("Ex.: apk, pdf, xml, jpg") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = filter.folderContains,
                onValueChange = { update(filter.copy(folderContains = it)) },
                label = { Text("Nome ou caminho da pasta") },
                placeholder = { Text("Ex.: WhatsApp, Downloads, Trabalho") },
                modifier = Modifier.fillMaxWidth()
            )
            Text("Ordenação", style = MaterialTheme.typography.labelMedium)
            ChipRow {
                SortMode.entries.forEach { sort ->
                    FilterChip(
                        selected = filter.sort == sort,
                        onClick = { update(filter.copy(sort = sort)) },
                        label = { Text(sortLabel(sort)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
private fun FileRow(file: ScannedFileEntity, onChecked: (Boolean) -> Unit, onOpen: () -> Unit) {
    val color = when (file.safetyLevel) {
        SafetyLevel.PROTEGIDO -> Color(0xFFFFE8E6)
        SafetyLevel.REVISAR -> Color(0xFFFFF3D6)
        SafetyLevel.CANDIDATO -> Color(0xFFE3F5EA)
    }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen), colors = CardDefaults.cardColors(containerColor = color)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = file.selected,
                onCheckedChange = onChecked,
                enabled = file.safetyLevel != SafetyLevel.PROTEGIDO
            )
            Column(Modifier.weight(1f)) {
                Text(reasonTitle(file), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(file.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${file.safetyLevel.name} • ${categoryName(file.category.name)} • ${bytes(file.size)}", style = MaterialTheme.typography.labelMedium)
                if (file.videoDurationMs != null) {
                    Text("${file.videoWidth ?: 0}×${file.videoHeight ?: 0} • ${file.videoDurationMs / 1000}s", style = MaterialTheme.typography.labelSmall)
                }
                Text(file.reason, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Toque para investigar e abrir ›", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun DetailScreen(state: MainUiState, vm: MainViewModel) {
    val file = state.files.firstOrNull { it.uri == state.selectedFileUri }
    if (file == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            BackHeader("Arquivo", vm, Screen.RESULTS)
            Text("O arquivo não está mais disponível nesta análise.")
        }
        return
    }
    val activeCarousel = state.carouselUris.filter { uri -> state.files.any { it.uri == uri } }
    val carouselIndex = activeCarousel.indexOf(file.uri)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BackHeader("Ficha do arquivo", vm, Screen.RESULTS) }
        item { CarouselControls(carouselIndex, activeCarousel.size, vm) }
        item {
            if (file.mimeType.startsWith("image/")) {
                AsyncImage(
                    model = Uri.parse(file.uri),
                    contentDescription = file.name,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    contentScale = ContentScale.Fit,
                    onError = { vm.reportPreviewError(file, it.result.throwable) }
                )
            } else {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE9EFFF))) {
                    Column(
                        Modifier.fillMaxWidth().aspectRatio(2f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(fileTypeSymbol(file), style = MaterialTheme.typography.displayMedium)
                        Text(file.mimeType, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = safetyColor(file.safetyLevel))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(reasonTitle(file), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(file.name, style = MaterialTheme.typography.titleMedium)
                    Text("Decisão do motor: ${file.safetyLevel.name} • ${categoryName(file.category.name)}")
                    Text("Confiança estimada: ${(file.confidence * 100).toInt()}%")
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Por que foi separado?", fontWeight = FontWeight.Bold)
                    Text(file.reason)
                }
            }
        }
        item {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Informações para conferência", fontWeight = FontWeight.Bold)
                    MetadataLine("Pasta", file.relativePath.substringBeforeLast('/', "Pasta raiz"))
                    MetadataLine("Caminho", file.relativePath)
                    MetadataLine("Tipo", file.mimeType)
                    MetadataLine("Tamanho", bytes(file.size))
                    MetadataLine("Modificado", date(file.modifiedAt))
                    MetadataLine("SHA-256", file.sha256)
                    file.perceptualHash?.let { MetadataLine("Hash visual", it.toULong().toString(16)) }
                    file.videoDurationMs?.let { MetadataLine("Vídeo", "${it / 1000}s • ${file.videoWidth ?: 0}×${file.videoHeight ?: 0}") }
                    if (file.ocrText.isNotBlank()) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text("Texto reconhecido localmente", fontWeight = FontWeight.Bold)
                        Text(file.ocrText.take(1_500), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Button(
                onClick = { vm.openFile(file) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Abrir arquivo") }
        }
        item {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("Sua decisão", fontWeight = FontWeight.Bold)
                    Text("Você pode corrigir o nível sugerido. Marcar como PROTEGIDO também remove o item de qualquer seleção.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SafetyLevel.entries.forEach { level ->
                            FilterChip(
                                selected = file.safetyLevel == level,
                                onClick = { vm.setSafety(file, level) },
                                label = { Text(level.name) }
                            )
                        }
                    }
                }
            }
        }
        item {
            if (file.safetyLevel == SafetyLevel.PROTEGIDO) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8E6))) {
                    Text("Este arquivo está PROTEGIDO e não pode ser enviado ao Lixo.", Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { vm.select(file, !file.selected) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (file.selected) "Remover da seleção para o Lixo" else "Adicionar à seleção para o Lixo") }
            }
        }
        item { CarouselControls(carouselIndex, activeCarousel.size, vm) }
    }
}

@Composable
private fun CarouselControls(index: Int, total: Int, vm: MainViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { vm.moveDetail(-1) }, enabled = index > 0, modifier = Modifier.weight(1f)) {
            Text("← Anterior")
        }
        Text(if (index >= 0) "${index + 1} / $total" else "— / $total", fontWeight = FontWeight.Bold)
        Button(onClick = { vm.moveDetail(1) }, enabled = index >= 0 && index < total - 1, modifier = Modifier.weight(1f)) {
            Text("Próximo →")
        }
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Column(Modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FoldersScreen(state: MainUiState, vm: MainViewModel, chooseSource: () -> Unit, chooseTrash: () -> Unit, chooseLogs: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader("Pastas monitoradas", vm)
        FolderCard("Pasta para análise", state.sourceTree, "Escolher pasta", chooseSource)
        FolderCard("Lixo / Quarentena externa", state.trashTree, "Escolher pasta Lixo", chooseTrash)
        FolderCard("Logs de erro", state.logTree, "Escolher pasta de logs", chooseLogs)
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
private fun SettingsScreen(state: MainUiState, vm: MainViewModel, chooseSource: () -> Unit, chooseTrash: () -> Unit, chooseLogs: () -> Unit) {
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
        FolderCard("Pasta de logs de erro", state.logTree, "Alterar", chooseLogs)
        OutlinedButton(onClick = vm::writeTestLog, enabled = state.logTree != null, modifier = Modifier.fillMaxWidth()) {
            Text("Gravar log de teste")
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8E6))) {
            Text("Regra permanente: este aplicativo não possui Excluir nem Esvaziar Lixo.", Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BackHeader(title: String, vm: MainViewModel, destination: Screen = Screen.HOME) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { vm.navigate(destination) }) { Text("Voltar") }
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

private fun reasonTitle(file: ScannedFileEntity): String = when (file.category) {
    FileCategory.DUPLICADO -> "CÓPIA IDÊNTICA"
    FileCategory.FOTO_SEMELHANTE -> "MUITO PARECIDA"
    FileCategory.FOTO_RUIM -> "POSSÍVEL DESCARTE"
    FileCategory.SCREENSHOT -> "CAPTURA DE TELA"
    FileCategory.VIDEO_GRANDE -> "VÍDEO GRANDE"
    FileCategory.GUIA -> "POSSÍVEL GUIA FISCAL"
    FileCategory.COMPROVANTE -> "POSSÍVEL COMPROVANTE"
    FileCategory.DOCUMENTO_PESSOAL -> "DOCUMENTO SENSÍVEL"
    FileCategory.FOTO_PESSOAL -> "PESSOAS DETECTADAS"
    FileCategory.DOCUMENTO -> "DOCUMENTO PARA REVISÃO"
    FileCategory.VIDEO -> "VÍDEO PARA REVISÃO"
    FileCategory.NAO_CLASSIFICADO -> "NÃO CLASSIFICADO"
}

private fun safetyColor(level: SafetyLevel): Color = when (level) {
    SafetyLevel.PROTEGIDO -> Color(0xFFFFE8E6)
    SafetyLevel.REVISAR -> Color(0xFFFFF3D6)
    SafetyLevel.CANDIDATO -> Color(0xFFE3F5EA)
}

private fun kindLabel(kind: FileKind): String = when (kind) {
    FileKind.ALL -> "Todos"
    FileKind.IMAGE -> "Imagens"
    FileKind.VIDEO -> "Vídeos"
    FileKind.PDF -> "PDF"
    FileKind.APK -> "APK"
    FileKind.DOCUMENT -> "Documentos"
    FileKind.ARCHIVE -> "Compactados"
    FileKind.AUDIO -> "Áudios"
    FileKind.OTHER -> "Outros"
}

private fun sortLabel(sort: SortMode): String = when (sort) {
    SortMode.LARGEST -> "Maiores primeiro"
    SortMode.NEWEST -> "Mais recentes"
    SortMode.OLDEST -> "Mais antigos"
    SortMode.NAME -> "Nome"
}

private fun fileTypeSymbol(file: ScannedFileEntity): String = when {
    file.name.endsWith(".apk", true) -> "APK"
    file.name.endsWith(".pdf", true) -> "PDF"
    file.mimeType.startsWith("video/") -> "▶"
    file.mimeType.startsWith("audio/") -> "♫"
    else -> "ARQUIVO"
}
