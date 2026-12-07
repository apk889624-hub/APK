package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdminRepository
import com.example.model.AdminUser
import com.example.model.DashboardMetrics
import com.example.model.FieldTask
import com.example.model.SalesTransaction
import com.example.model.TaskStatus
import com.example.model.TransactionType
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyInfo
import com.example.util.ReportExporter

@Composable
fun DashboardScreen(
    adminUser: AdminUser,
    metrics: DashboardMetrics,
    recentTransactions: List<SalesTransaction>,
    pendingTasks: List<FieldTask>,
    onNavigateEmployees: () -> Unit,
    onNavigateRetailers: () -> Unit,
    onNavigateOperations: (Int) -> Unit,
    onNavigateReports: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Executive Hero Summary Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_admin_hero_banner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xEA111827), Color(0xBB8E0000))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back, ${adminUser.displayName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Today • ${AdminRepository.todayDateKey()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                            Surface(
                                color = Color(0x33FFFFFF),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = "${metrics.todayPresentCount} Present",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TODAY'S SALES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFCA5A5)
                                )
                                Text(
                                    text = ReportExporter.formatCurrency(metrics.todaySales),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TODAY'S RECHARGE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF86EFAC)
                                )
                                Text(
                                    text = ReportExporter.formatCurrency(metrics.todayRecharge),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        RevenueSplitBar(
                            sales = metrics.todaySales,
                            recharge = metrics.todayRecharge
                        )
                    }
                }
            }
        }

        // Core 7 KPI Grid (2 rows + 1 wide or 2-col pairs)
        item {
            Text(
                text = "Field Operations Overview",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        title = "Total Employees",
                        value = metrics.totalEmployees.toString(),
                        icon = Icons.Filled.Groups,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateEmployees
                    )
                    MetricTile(
                        title = "Active Employees",
                        value = metrics.activeEmployees.toString(),
                        icon = Icons.Filled.CheckCircle,
                        accentColor = EmeraldTertiary,
                        containerColor = EmeraldContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateEmployees
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        title = "Inactive Employees",
                        value = metrics.inactiveEmployees.toString(),
                        icon = Icons.Filled.PersonOff,
                        accentColor = AmberWarning,
                        containerColor = AmberContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateEmployees
                    )
                    MetricTile(
                        title = "Total Retailers",
                        value = metrics.totalRetailers.toString(),
                        icon = Icons.Filled.Storefront,
                        accentColor = SkyInfo,
                        containerColor = SkyContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateRetailers
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        title = "Today's Sales",
                        value = ReportExporter.formatCurrency(metrics.todaySales),
                        icon = Icons.Filled.PointOfSale,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateOperations(1) }
                    )
                    MetricTile(
                        title = "Today's Recharge",
                        value = ReportExporter.formatCurrency(metrics.todayRecharge),
                        icon = Icons.Filled.Bolt,
                        accentColor = EmeraldTertiary,
                        containerColor = EmeraldContainer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateOperations(1) }
                    )
                }

                MetricTile(
                    title = "Pending Tasks",
                    value = "${metrics.pendingTasks} Open Tasks",
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    accentColor = AmberWarning,
                    containerColor = AmberContainer,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigateOperations(2) }
                )
            }
        }

        // Quick Actions Strip
        item {
            Text(
                text = "Quick Operations",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = onNavigateEmployees,
                        label = { Text("Manage Staff") },
                        leadingIcon = { Icon(Icons.Filled.PersonOutline, null, Modifier.size(18.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = { onNavigateOperations(0) },
                        label = { Text("Attendance") },
                        leadingIcon = { Icon(Icons.Filled.CheckCircle, null, Modifier.size(18.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = { onNavigateOperations(1) },
                        label = { Text("Log Sale/Recharge") },
                        leadingIcon = { Icon(Icons.Filled.AccountBalanceWallet, null, Modifier.size(18.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = { onNavigateOperations(3) },
                        label = { Text("Send Alert") },
                        leadingIcon = { Icon(Icons.Filled.NotificationsActive, null, Modifier.size(18.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = onNavigateReports,
                        label = { Text("PDF & Excel") }
                    )
                }
            }
        }

        // Pending Tasks Preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Field Tasks",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${pendingTasks.size} pending",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (pendingTasks.isEmpty()) {
            item {
                EmptyDashboardCard(
                    title = "All caught up on tasks",
                    subtitle = "Assign tasks to field executives from Operations > Tasks."
                )
            }
        } else {
            items(pendingTasks.take(3), key = { it.id }) { task ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { onNavigateOperations(2) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${task.assignedEmployeeName} • Due ${task.dueDateKey}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = AmberContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = task.priorityEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recent Sales & Recharges
        item {
            Text(
                text = "Recent Sales & Recharges",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (recentTransactions.isEmpty()) {
            item {
                EmptyDashboardCard(
                    title = "No transactions logged yet",
                    subtitle = "Record daily sales or retailer recharges from Operations > Sales."
                )
            }
        } else {
            items(recentTransactions.take(4), key = { it.id }) { txn ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { onNavigateOperations(1) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (txn.typeEnum == TransactionType.SALE) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    EmeraldContainer
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (txn.typeEnum == TransactionType.SALE) {
                                            Icons.Filled.PointOfSale
                                        } else {
                                            Icons.Filled.Bolt
                                        },
                                        contentDescription = null,
                                        tint = if (txn.typeEnum == TransactionType.SALE) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            EmeraldTertiary
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${txn.retailerName} (${txn.category})",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${txn.employeeName} • ${txn.dateKey}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = ReportExporter.formatCurrency(txn.amount),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = if (txn.typeEnum == TransactionType.SALE) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                EmeraldTertiary
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = containerColor,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RevenueSplitBar(sales: Double, recharge: Double) {
    val total = sales + recharge
    val salesFraction = if (total > 0.0) (sales / total).toFloat().coerceIn(0.05f, 0.95f) else 0.5f

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            drawRect(color = Color(0x33FFFFFF), size = size)
            if (total > 0.0) {
                val splitX = size.width * salesFraction
                drawRoundRect(
                    color = Color(0xFFFCA5A5),
                    topLeft = Offset.Zero,
                    size = Size(splitX, size.height),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = Color(0xFF4ADE80),
                    topLeft = Offset(splitX + 4f, 0f),
                    size = Size((size.width - splitX - 4f).coerceAtLeast(0f), size.height),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (total > 0.0) {
                "Sales ${(salesFraction * 100).toInt()}% • Recharge ${100 - (salesFraction * 100).toInt()}%"
            } else {
                "Awaiting today's field sales & recharge entries"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE2E8F0)
        )
    }
}

@Composable
private fun EmptyDashboardCard(title: String, subtitle: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
