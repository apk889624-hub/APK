package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EmployeePerformanceSummary
import com.example.model.ReportPeriod
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.MonoFontFamily
import com.example.util.ReportBundle
import com.example.util.ReportExporter
import java.io.File

@Composable
fun ReportsScreen(
    buildReportBundle: (ReportPeriod) -> ReportBundle,
    onExportPdfCache: (ReportPeriod) -> Result<File>,
    onExportExcelCache: (ReportPeriod) -> Result<File>,
    onSavePdfUri: (Uri, ReportPeriod) -> Unit,
    onSaveExcelUri: (Uri, ReportPeriod) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.DAILY) }
    val bundle = remember(selectedPeriod, buildReportBundle(selectedPeriod)) {
        buildReportBundle(selectedPeriod)
    }

    val pdfSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { onSavePdfUri(it, selectedPeriod) }
    }

    val excelSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        uri?.let { onSaveExcelUri(it, selectedPeriod) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Reports & Analytics", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Daily, weekly, and monthly distributor performance with PDF & Excel export.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportPeriod.entries.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.label) }
                    )
                }
            }
        }

        // KPI Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${selectedPeriod.label} Financial Summary", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportKpiBox(
                            label = "Sales",
                            value = ReportExporter.formatCurrency(bundle.totalSales),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        ReportKpiBox(
                            label = "Recharge",
                            value = ReportExporter.formatCurrency(bundle.totalRecharge),
                            color = EmeraldTertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportKpiBox(
                            label = "Commission",
                            value = ReportExporter.formatCurrency(bundle.totalCommission),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        ReportKpiBox(
                            label = "Present Logs",
                            value = "${bundle.presentCount}/${bundle.attendanceCount}",
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Export Actions Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Export ${selectedPeriod.label} Report", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onExportPdfCache(selectedPeriod)
                                    .onSuccess { file ->
                                        ReportExporter.shareFile(context, file, "application/pdf", "Share PDF Report")
                                    }
                                    .onFailure { onShowMessage(it.message ?: "PDF export failed") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.export_pdf))
                        }
                        Button(
                            onClick = {
                                onExportExcelCache(selectedPeriod)
                                    .onSuccess { file ->
                                        ReportExporter.shareFile(
                                            context,
                                            file,
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "Share Excel Report"
                                        )
                                    }
                                    .onFailure { onShowMessage(it.message ?: "Excel export failed") }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_excel_button")
                        ) {
                            Icon(Icons.Filled.TableChart, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.export_excel))
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                pdfSaveLauncher.launch("RP_BOY_${selectedPeriod.name}_Report.pdf")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save PDF", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                excelSaveLauncher.launch("RP_BOY_${selectedPeriod.name}_Report.xlsx")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save .XLSX", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Visual Revenue Bar Chart for Top Employees
        if (bundle.summaries.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Employee Revenue Comparison", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Crimson: Sales • Emerald: Recharge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        EmployeeRevenueChart(summaries = bundle.summaries.take(5))
                    }
                }
            }
        }

        item {
            Text(
                "Employee Performance (${bundle.summaries.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (bundle.summaries.isEmpty()) {
            item {
                Text(
                    "No employee performance data available for this period yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(bundle.summaries, key = { it.employee.id }) { summary ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${summary.employee.name} (${summary.employee.employeeCode})",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${summary.employee.territory} • ${summary.completedTransactions} txns • ${summary.presentDays}d present",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(color = EmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "${summary.targetAchievementPercent}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = EmeraldTertiary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Sales: ${ReportExporter.formatCurrency(summary.totalSales)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Recharge: ${ReportExporter.formatCurrency(summary.totalRecharge)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = EmeraldTertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmployeeRevenueChart(summaries: List<EmployeePerformanceSummary>) {
    val maxVal = summaries.maxOfOrNull { it.totalRevenue }?.coerceAtLeast(1.0) ?: 1.0
    val primaryColor = MaterialTheme.colorScheme.primary
    val rechargeColor = EmeraldTertiary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        summaries.forEach { item ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        item.employee.name,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        ReportExporter.formatCurrency(item.totalRevenue),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                ) {
                    drawRoundRect(
                        color = trackColor,
                        size = size,
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    val salesW = ((item.totalSales / maxVal) * size.width).toFloat()
                    val rechargeW = ((item.totalRecharge / maxVal) * size.width).toFloat()
                    if (salesW > 0f) {
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset.Zero,
                            size = Size(salesW, size.height),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                    }
                    if (rechargeW > 0f) {
                        drawRoundRect(
                            color = rechargeColor,
                            topLeft = Offset(salesW, 0f),
                            size = Size(rechargeW.coerceAtMost(size.width - salesW), size.height),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                    }
                }
            }
        }
    }
}
