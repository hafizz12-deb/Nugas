package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JejakThemeTokens
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Lightweight, zero-dependency scientific/basic calculator modal sheet.
 * Uses a safe pure-Kotlin recursive descent parser for instant calculation with zero lag.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorSheet(
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var expression by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf<String?>(null) }

    val livePreview = remember(expression) {
        if (expression.isBlank()) ""
        else evaluateExpression(expression)?.let { formatCalcNumber(it) }.orEmpty()
    }

    fun appendToken(token: String) {
        expression = when {
            expression == "Error" -> token
            lastResult != null && token in setOf("+", "−", "×", "÷", "%", "^2") -> {
                val base = lastResult.orEmpty()
                lastResult = null
                base + token
            }
            lastResult != null && token.all { it.isDigit() || it == '.' } -> {
                lastResult = null
                token
            }
            else -> {
                lastResult = null
                expression + token
            }
        }
    }

    fun computeEquals() {
        if (expression.isBlank()) return
        val value = evaluateExpression(expression)
        if (value == null || value.isNaN() || value.isInfinite()) {
            lastResult = null
            expression = "Error"
        } else {
            val formatted = formatCalcNumber(value)
            lastResult = formatted
            expression = formatted
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    MonoEyebrow(text = "Alat belajar", color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Kalkulator",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // Display Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, ext.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = expression.ifEmpty { "0" },
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (expression.length > 12) 26.sp else 34.sp,
                    ),
                    color = if (expression == "Error") ext.danger else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth().testTag("calculator_display"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (expression.isNotBlank() && livePreview.isNotBlank() && livePreview != expression) {
                        "= $livePreview"
                    } else {
                        " "
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Quick School Scientific Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("(" to "(", ")" to ")", "√" to "√(", "x²" to "^2", "π" to "π").forEach { (label, token) ->
                    CalcKey(
                        label = label,
                        containerColor = ext.brassContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        height = 48.dp,
                        onClick = { appendToken(token) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Standard 4x5 Grid
            val rows = listOf(
                listOf("C", "⌫", "%", "÷"),
                listOf("7", "8", "9", "×"),
                listOf("4", "5", "6", "−"),
                listOf("1", "2", "3", "+"),
                listOf("00", "0", ".", "="),
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { key ->
                        val isEquals = key == "="
                        val isClear = key == "C"
                        val isOperator = key in setOf("÷", "×", "−", "+", "%", "⌫")
                        val bg = when {
                            isEquals -> MaterialTheme.colorScheme.primary
                            isClear -> ext.dangerContainer
                            isOperator -> MaterialTheme.colorScheme.surfaceContainerHigh
                            else -> MaterialTheme.colorScheme.surface
                        }
                        val fg = when {
                            isEquals -> MaterialTheme.colorScheme.onPrimary
                            isClear -> ext.danger
                            isOperator -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onBackground
                        }
                        CalcKey(
                            label = if (key == ".") "," else key,
                            containerColor = bg,
                            contentColor = fg,
                            height = 56.dp,
                            onClick = {
                                when (key) {
                                    "C" -> {
                                        expression = ""
                                        lastResult = null
                                    }
                                    "⌫" -> {
                                        lastResult = null
                                        expression = if (expression == "Error" || expression.isEmpty()) {
                                            ""
                                        } else {
                                            expression.dropLast(1)
                                        }
                                    }
                                    "=" -> computeEquals()
                                    else -> appendToken(key)
                                }
                            },
                            testTag = "calc_key_$key",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    containerColor: Color,
    contentColor: Color,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val ext = JejakThemeTokens.colors
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(1.dp, ext.hairline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
        )
    }
}

private fun formatCalcNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "Error"
    val clean = if (value == -0.0) 0.0 else value
    val bd = runCatching {
        BigDecimal.valueOf(clean).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros()
    }.getOrNull() ?: return clean.toString()
    return bd.toPlainString()
}

private fun evaluateExpression(raw: String): Double? {
    if (raw.isBlank()) return null
    val normalized = raw
        .replace(" ", "")
        .replace("×", "*")
        .replace("÷", "/")
        .replace("−", "-")
        .replace(",", ".")
        .replace("π", "p")
        .replace("√", "s")
    return runCatching {
        val parser = CalcParser(normalized)
        val result = parser.parseExpression()
        if (parser.hasMore()) null else result
    }.getOrNull()
}

private class CalcParser(private val s: String) {
    private var pos = 0

    fun hasMore(): Boolean = pos < s.length

    private fun peek(): Char? = if (pos < s.length) s[pos] else null

    private fun consume(): Char = s[pos++]

    fun parseExpression(): Double {
        var value = parseTerm()
        while (true) {
            when (peek()) {
                '+' -> {
                    consume()
                    value += parseTerm()
                }
                '-' -> {
                    consume()
                    value -= parseTerm()
                }
                else -> return value
            }
        }
    }

    private fun parseTerm(): Double {
        var value = parsePostfix()
        while (true) {
            when (peek()) {
                '*' -> {
                    consume()
                    value *= parsePostfix()
                }
                '/' -> {
                    consume()
                    val divisor = parsePostfix()
                    value = if (divisor == 0.0) Double.NaN else value / divisor
                }
                '(', 'p', 's' -> {
                    // Implicit multiplication e.g. 2(3), 2π, 2√9
                    value *= parsePostfix()
                }
                else -> return value
            }
        }
    }

    private fun parsePostfix(): Double {
        var value = parseUnary()
        while (true) {
            when {
                peek() == '%' -> {
                    consume()
                    value /= 100.0
                }
                peek() == '^' -> {
                    consume()
                    val exp = parseUnary()
                    value = value.pow(exp)
                }
                else -> return value
            }
        }
    }

    private fun parseUnary(): Double {
        return when (peek()) {
            '+' -> {
                consume()
                parseUnary()
            }
            '-' -> {
                consume()
                -parseUnary()
            }
            's' -> {
                consume()
                val inner = parsePostfix()
                if (inner < 0.0) Double.NaN else sqrt(inner)
            }
            else -> parsePrimary()
        }
    }

    private fun parsePrimary(): Double {
        val ch = peek() ?: return Double.NaN
        return when {
            ch == '(' -> {
                consume()
                val v = parseExpression()
                if (peek() == ')') consume()
                v
            }
            ch == 'p' -> {
                consume()
                PI
            }
            ch.isDigit() || ch == '.' -> {
                val start = pos
                while (peek()?.let { it.isDigit() || it == '.' } == true) {
                    consume()
                }
                s.substring(start, pos).toDoubleOrNull() ?: Double.NaN
            }
            else -> Double.NaN
        }
    }
}
