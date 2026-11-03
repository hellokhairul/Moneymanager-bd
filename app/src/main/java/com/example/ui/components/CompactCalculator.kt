package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.EmeraldSecondaryDark
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen

@Composable
fun FloatingCalculatorButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 6.dp,
        tonalElevation = 6.dp,
        modifier = modifier
            .size(52.dp)
            .testTag("floating_calculator_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Calculate,
                contentDescription = "ক্যালকুলেটর খুলুন",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
fun CompactCalculatorDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var expression by remember { mutableStateOf("") }
    var resultDisplay by remember { mutableStateOf("0") }

    fun evaluate(expr: String): String {
        return try {
            val clean = expr.replace("×", "*").replace("÷", "/")
            if (clean.isBlank()) return "0"
            val res = evalMath(clean)
            if (res % 1.0 == 0.0) res.toLong().toString() else String.format(java.util.Locale.US, "%.2f", res)
        } catch (_: Exception) {
            ""
        }
    }

    fun onButtonClick(btn: String) {
        when (btn) {
            "C" -> {
                expression = ""
                resultDisplay = "0"
            }
            "⌫" -> {
                if (expression.isNotEmpty()) {
                    expression = expression.dropLast(1)
                    resultDisplay = evaluate(expression).ifEmpty { "0" }
                }
            }
            "=" -> {
                val eval = evaluate(expression)
                if (eval.isNotEmpty()) {
                    resultDisplay = eval
                    expression = eval
                }
            }
            "+", "-", "×", "÷" -> {
                if (expression.isNotEmpty() && expression.last() in listOf('+', '-', '×', '÷')) {
                    expression = expression.dropLast(1) + btn
                } else if (expression.isNotEmpty()) {
                    expression += btn
                } else if (btn == "-") {
                    expression += btn
                }
            }
            else -> {
                // digits and dot
                expression += btn
                val eval = evaluate(expression)
                if (eval.isNotEmpty()) {
                    resultDisplay = eval
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .width(300.dp)
                .testTag("compact_calculator_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                // Header with title and close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Calculate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ক্যালকুলেটর",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row {
                        // Copy Result Button
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("calc_result", resultDisplay)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "কপি করা হয়েছে: $resultDisplay", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "কপি করুন",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Close Button
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Display Screen
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = expression.ifEmpty { "0" },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = resultDisplay,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 24.sp
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Calculator Buttons Grid (4x5)
                val buttons = listOf(
                    listOf("C", "÷", "×", "⌫"),
                    listOf("7", "8", "9", "-"),
                    listOf("4", "5", "6", "+"),
                    listOf("1", "2", "3", "="),
                    listOf("0", "00", ".", "=")
                )

                // Layout rows
                val row1 = listOf("C", "÷", "×", "⌫")
                val row2 = listOf("7", "8", "9", "-")
                val row3 = listOf("4", "5", "6", "+")
                val row4 = listOf("1", "2", "3", "=")
                val row5 = listOf("0", "00", ".", "=")

                listOf(row1, row2, row3, row4, row5).forEachIndexed { rowIndex, row ->
                    if (rowIndex == 4) {
                        // 0, 00, ., =
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CalcKey(label = "0", modifier = Modifier.weight(1f)) { onButtonClick("0") }
                            CalcKey(label = "00", modifier = Modifier.weight(1f)) { onButtonClick("00") }
                            CalcKey(label = ".", modifier = Modifier.weight(1f)) { onButtonClick(".") }
                            CalcKey(
                                label = "=",
                                isAction = true,
                                modifier = Modifier.weight(1f)
                            ) { onButtonClick("=") }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { btn ->
                                val isOperator = btn in listOf("+", "-", "×", "÷")
                                val isClear = btn in listOf("C", "⌫")
                                val isEqual = btn == "="
                                CalcKey(
                                    label = btn,
                                    isOperator = isOperator,
                                    isClear = isClear,
                                    isAction = isEqual,
                                    modifier = Modifier.weight(1f)
                                ) { onButtonClick(btn) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    isOperator: Boolean = false,
    isClear: Boolean = false,
    isAction: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = when {
        isAction -> MaterialTheme.colorScheme.primary
        isClear -> ExpenseRed.copy(alpha = 0.15f)
        isOperator -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val textColor = when {
        isAction -> Color.White
        isClear -> ExpenseRed
        isOperator -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = textColor
            )
        )
    }
}

/**
 * Simple arithmetic expression evaluator supporting +, -, *, /
 */
private fun evalMath(str: String): Double {
    return object : Any() {
        var pos = -1
        var ch = 0

        fun nextChar() {
            ch = if (++pos < str.length) str[pos].code else -1
        }

        fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < str.length) throw RuntimeException("Unexpected: " + ch.toChar())
            return x
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                if (eat('+'.code)) x += parseTerm()
                else if (eat('-'.code)) x -= parseTerm()
                else return x
            }
        }

        fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                if (eat('*'.code)) x *= parseFactor()
                else if (eat('/'.code)) {
                    val divisor = parseFactor()
                    if (divisor == 0.0) throw ArithmeticException("Division by zero")
                    x /= divisor
                } else return x
            }
        }

        fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else {
                throw RuntimeException("Unexpected: " + ch.toChar())
            }
            return x
        }
    }.parse()
}
