package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.ScientificCalculatorEngine
import com.example.domain.StudentToolsEngine
import com.example.domain.UnitCategory
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs

@Composable
fun EquationSolverPane(modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    var mode by remember { mutableIntStateOf(0) } // 0 = Linear string, 1 = Quadratic
    var linearInput by remember { mutableStateOf("2x + 5 = 15") }

    var aText by remember { mutableStateOf("1") }
    var bText by remember { mutableStateOf("-5") }
    var cText by remember { mutableStateOf("6") }

    val solution = remember(mode, linearInput, aText, bText, cText) {
        if (mode == 0) {
            StudentToolsEngine.solveLinearEquation(linearInput)
        } else {
            StudentToolsEngine.solveQuadratic(
                a = aText.toDoubleOrNull() ?: 0.0,
                b = bText.toDoubleOrNull() ?: 0.0,
                c = cText.toDoubleOrNull() ?: 0.0
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Functions, null, tint = MaterialTheme.colorScheme.primary)
                    Text(s.equationSolverTitle, style = MaterialTheme.typography.titleMedium)
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text(s.linearModeLabel) }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text(s.quadraticModeLabel) }
                }

                if (mode == 0) {
                    OutlinedTextField(
                        value = linearInput,
                        onValueChange = { linearInput = it },
                        label = { Text(s.enterLinearEqLabel) },
                        placeholder = { Text("2x + 5 = 15") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("equation_linear_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("2x + 5 = 15", "3(x - 2) = 12", "5x - 4 = 2x + 11", "4y + 8 = 32").forEach { ex ->
                            FilterChip(
                                selected = linearInput == ex,
                                onClick = { linearInput = ex },
                                label = { Text(ex) }
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = aText,
                            onValueChange = { aText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                            label = { Text("a (x²)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bText,
                            onValueChange = { bText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                            label = { Text("b (x)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cText,
                            onValueChange = { cText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                            label = { Text("c") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Surface(
                    color = if (solution.isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = solution.answerSummary,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (solution.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("equation_answer_text")
                        )
                        if (solution.steps.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            solution.steps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun PercentageCalculatorPane(modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    var pct1 by remember { mutableStateOf("15") }
    var base1 by remember { mutableStateOf("800") }

    var part2 by remember { mutableStateOf("425") }
    var total2 by remember { mutableStateOf("500") }

    var from3 by remember { mutableStateOf("200") }
    var to3 by remember { mutableStateOf("250") }

    val ans1 = StudentToolsEngine.percentOf(pct1.toDoubleOrNull() ?: 0.0, base1.toDoubleOrNull() ?: 0.0)
    val ans2 = StudentToolsEngine.whatPercent(part2.toDoubleOrNull() ?: 0.0, total2.toDoubleOrNull() ?: 0.0)
    val ans3 = StudentToolsEngine.percentChange(from3.toDoubleOrNull() ?: 0.0, to3.toDoubleOrNull() ?: 0.0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mode 1: What is X% of Y
        PercentSectionCard(
            title = s.pctWhatIsXofY,
            leftLabel = s.pctPercentLabel,
            leftVal = pct1,
            onLeftChange = { pct1 = it.filter { c -> c.isDigit() || c == '.' } },
            rightLabel = s.pctOfValueLabel,
            rightVal = base1,
            onRightChange = { base1 = it.filter { c -> c.isDigit() || c == '.' } },
            resultText = "${pct1.ifBlank { "0" }}% of ${base1.ifBlank { "0" }} = ${ScientificCalculatorEngine.formatResult(ans1)}"
        )

        // Mode 2: Marks / Share %
        PercentSectionCard(
            title = s.pctXisWhatPctY,
            leftLabel = s.pctObtainedLabel,
            leftVal = part2,
            onLeftChange = { part2 = it.filter { c -> c.isDigit() || c == '.' } },
            rightLabel = s.pctTotalMaxLabel,
            rightVal = total2,
            onRightChange = { total2 = it.filter { c -> c.isDigit() || c == '.' } },
            resultText = if (ans2 == null) "Enter Total > 0" else "${ScientificCalculatorEngine.formatResult(ans2)}%"
        )

        // Mode 3: % Increase / Decrease
        val changeLabel = when {
            ans3 == null -> "Enter Start Value > 0"
            ans3 >= 0.0 -> "+${ScientificCalculatorEngine.formatResult(ans3)}%"
            else -> "−${ScientificCalculatorEngine.formatResult(abs(ans3))}%"
        }
        PercentSectionCard(
            title = s.pctIncDec,
            leftLabel = s.pctOldValLabel,
            leftVal = from3,
            onLeftChange = { from3 = it.filter { c -> c.isDigit() || c == '.' } },
            rightLabel = s.pctNewValLabel,
            rightVal = to3,
            onRightChange = { to3 = it.filter { c -> c.isDigit() || c == '.' } },
            resultText = changeLabel
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PercentSectionCard(
    title: String,
    leftLabel: String,
    leftVal: String,
    onLeftChange: (String) -> Unit,
    rightLabel: String,
    rightVal: String,
    onRightChange: (String) -> Unit,
    resultText: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Percent, null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = leftVal,
                    onValueChange = onLeftChange,
                    label = { Text(leftLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rightVal,
                    onValueChange = onRightChange,
                    label = { Text(rightLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = resultText,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
fun UnitConverterPane(modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    var category by remember { mutableStateOf(UnitCategory.LENGTH) }
    val units = remember(category) { StudentToolsEngine.unitsFor(category) }
    var fromIndex by remember(category) { mutableIntStateOf(if (category == UnitCategory.LENGTH) 2 else if (category == UnitCategory.WEIGHT) 2 else 0) }
    var toIndex by remember(category) { mutableIntStateOf(if (category == UnitCategory.LENGTH) 5 else if (category == UnitCategory.WEIGHT) 1 else 1) }
    var valueText by remember { mutableStateOf("10") }

    val fromUnit = units.getOrElse(fromIndex) { units.first() }
    val toUnit = units.getOrElse(toIndex) { units.last() }
    val inputVal = valueText.toDoubleOrNull() ?: 0.0
    val converted = StudentToolsEngine.convertUnit(inputVal, fromUnit, toUnit)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.unitConverterTitle, style = MaterialTheme.typography.titleMedium)

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    UnitCategory.entries.forEachIndexed { idx, cat ->
                        val catLabel = when (cat) {
                            UnitCategory.LENGTH -> s.catLength
                            UnitCategory.WEIGHT -> s.catWeight
                            UnitCategory.TEMPERATURE -> s.catTemp
                        }
                        SegmentedButton(
                            selected = category == cat,
                            onClick = { category = cat },
                            shape = SegmentedButtonDefaults.itemShape(idx, UnitCategory.entries.size)
                        ) { Text(catLabel) }
                    }
                }

                OutlinedTextField(
                    value = valueText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() || it == '.' || it == '-' }
                        valueText = cleaned.take(14)
                    },
                    label = { Text("${s.valueLabel} (${fromUnit.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("unit_converter_input")
                )

                Text(s.fromUnit, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    units.forEachIndexed { idx, u ->
                        FilterChip(
                            selected = fromIndex == idx,
                            onClick = { fromIndex = idx },
                            label = { Text("${u.label} (${u.symbol})") }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.toUnit, style = MaterialTheme.typography.labelMedium)
                    IconButton(onClick = {
                        val tmp = fromIndex
                        fromIndex = toIndex
                        toIndex = tmp
                    }) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap units", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    units.forEachIndexed { idx, u ->
                        FilterChip(
                            selected = toIndex == idx,
                            onClick = { toIndex = idx },
                            label = { Text("${u.label} (${u.symbol})") }
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${ScientificCalculatorEngine.formatResult(inputVal)} ${fromUnit.symbol} =",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "${ScientificCalculatorEngine.formatResult(converted)} ${toUnit.symbol}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                HorizontalDivider()
                Text(s.allEquivalents, style = MaterialTheme.typography.labelMedium)
                units.forEach { target ->
                    val v = StudentToolsEngine.convertUnit(inputVal, fromUnit, target)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(target.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${ScientificCalculatorEngine.formatResult(v)} ${target.symbol}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
