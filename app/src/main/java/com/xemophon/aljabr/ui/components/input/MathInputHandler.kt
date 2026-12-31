package com.xemophon.aljabr.ui.components.input

import com.xemophon.aljabr.ui.components.buttons.CalcButtonAction
import com.xemophon.aljabr.ui.components.buttons.Constants
import com.xemophon.aljabr.ui.components.buttons.ScientificType

data class InputState(
    val text: String,
    val cursorIndex: Int
)

/**
 * Per-field input constraints passed to [MathInputHandler.reduce].
 */
data class InputConfig(
    val emptyValue: String = "0",
    val allowImplicitMultiplication: Boolean = true,
    val allowOperators: Boolean = true,
    val allowDecimals: Boolean = true,
    val allowNegative: Boolean = true,
    val allowScientific: Boolean = true,
    val allowConstants: Boolean = true,
    val allowVariables: Boolean = true,
    val allowBrackets: Boolean = true,
    val allowPercentage: Boolean = true,
    val allowHex: Boolean = false,
    val clearOnNextDigit: Boolean = false
) {
    companion object {
        val Default = InputConfig()
        val EmptyExpression = InputConfig(emptyValue = "")
        val OdeCondition = InputConfig(emptyValue = "", allowImplicitMultiplication = false)
        val SignedDecimal = InputConfig(
            emptyValue = "",
            allowImplicitMultiplication = false,
            allowOperators = false,
            allowDecimals = true,
            allowNegative = true,
            allowScientific = false,
            allowConstants = false,
            allowVariables = false,
            allowBrackets = false,
            allowPercentage = false
        )
        val UnsignedInteger = InputConfig(
            emptyValue = "",
            allowImplicitMultiplication = false,
            allowOperators = false,
            allowDecimals = false,
            allowNegative = false,
            allowScientific = false,
            allowConstants = false,
            allowVariables = false,
            allowBrackets = false,
            allowPercentage = false
        )
        val HexOrNumeric = InputConfig(
            emptyValue = "",
            allowImplicitMultiplication = false,
            allowHex = true
        )
    }
}

object MathInputHandler {

    private val binaryOperators = setOf('+', '-', '×', '÷', '*', '/', '^')
    private val errorStates = setOf("Error", "NaN", "Infinity", "-Infinity")
    private val hexChars = setOf('A', 'B', 'C', 'D', 'E', 'F', 'a', 'b', 'c', 'd', 'e', 'f')

    /**
     * Atomic multi-character tokens used for both token-aware backspace and cursor snapping.
     * Ordered longest-first so compound tokens (e.g. "*asinh(") match before shorter suffixes.
     */
    private val functionTokens = listOf(
        "asinh(", "acosh(", "atanh(",
        "sinh(", "cosh(", "tanh(",
        "asin(", "acos(", "atan(",
        "sin(", "cos(", "tan(",
        "log(", "ln(", "abs(", "√("
    )

    private val backspaceTokens: List<String> = buildList {
        for (fn in functionTokens) {
            add(" × $fn")
            add(" * $fn")
            add("×$fn")
            add("*$fn")
            add(fn)
        }
        for (c in listOf("π", "e", "φ", "j", "i", "∞")) {
            add(" × $c")
            add(" * $c")
            add("×$c")
            add("*$c")
            add(c)
        }
        addAll(
            listOf(
                " ÷ ", " × ", " + ", " - ", " ^ ",
                " / ", " * ", " , ", ", ",
                "( )", "==", "0x",
                "!", "÷", "×", "/", "*"
            )
        )
    }.sortedByDescending { it.length }

    private val atomicSnapTokens: List<String> = (functionTokens + listOf("0x", "==", " , "))
        .sortedByDescending { it.length }

    fun isBinaryOperator(char: Char?): Boolean {
        return char != null && char in binaryOperators
    }

    /**
     * Snaps a raw character offset (e.g. from tapping on rendered text) to the nearest
     * valid token boundary so the cursor never lands inside a function token like `si|n(`.
     */
    fun snapCursorToTokenBoundary(text: String, rawIndex: Int): Int {
        val clamped = rawIndex.coerceIn(0, text.length)
        if (clamped == 0 || clamped == text.length) return clamped

        var i = 0
        while (i < text.length) {
            val matched = atomicSnapTokens.firstOrNull { token ->
                text.regionMatches(i, token, 0, token.length)
            }
            if (matched != null) {
                val end = i + matched.length
                if (clamped in (i + 1) until end) {
                    val distToStart = clamped - i
                    val distToEnd = end - clamped
                    return if (distToStart <= distToEnd) i else end
                }
                i = end
            } else {
                i++
            }
        }
        return clamped
    }

    /**
     * Unified entry point that maps any [CalcButtonAction] to the next [InputState]
     * according to [config]. Non-editing actions (Calculate, Graph, Done, mode toggles)
     * return [state] unchanged.
     */
    fun reduce(
        state: InputState,
        action: CalcButtonAction,
        config: InputConfig = InputConfig.Default
    ): InputState {
        return when (action) {
            is CalcButtonAction.Clear -> InputState(config.emptyValue, config.emptyValue.length)
            is CalcButtonAction.Backspace -> handleBackspace(state.text, state.cursorIndex, config)
            is CalcButtonAction.Symbol -> {
                val formula = action.formula
                when (formula) {
                    "( )", "()" -> {
                        if (!config.allowBrackets) state
                        else handleBrackets(state.text, state.cursorIndex, config)
                    }
                    "%" -> {
                        if (!config.allowPercentage) state
                        else handleSymbol(state.text, state.cursorIndex, "%", config)
                    }
                    else -> handleSymbol(state.text, state.cursorIndex, formula, config)
                }
            }
            is CalcButtonAction.Scientific -> {
                if (!config.allowScientific) state
                else handleScientific(state.text, state.cursorIndex, action, config)
            }
            is CalcButtonAction.Constant -> {
                if (!config.allowConstants) state
                else handleConstant(state.text, state.cursorIndex, action, config)
            }
            is CalcButtonAction.Variable -> {
                if (!config.allowVariables) state
                else handleVariable(state.text, state.cursorIndex, action.text, config)
            }
            is CalcButtonAction.Misc -> {
                insertText(
                    currentText = state.text,
                    cursorIndex = state.cursorIndex,
                    toInsert = action.text,
                    applyImplicitMultiplication = false,
                    config = config
                )
            }
            else -> state
        }
    }

    fun isImplicitMultiplicationNeeded(
        text: String,
        cursorIndex: Int,
        config: InputConfig = InputConfig.Default
    ): Boolean {
        if (!config.allowImplicitMultiplication) return false
        if (text.isEmpty() || (config.emptyValue == "0" && text == "0") || text in errorStates) return false
        val clampedIndex = cursorIndex.coerceIn(0, text.length)
        val lastChar = if (clampedIndex > 0) text[clampedIndex - 1] else null
        return lastChar != null && (
            lastChar.isDigit() ||
                lastChar.isLetter() ||
                lastChar == ')' ||
                lastChar == ']' ||
                lastChar == 'π' ||
                lastChar == 'φ' ||
                lastChar == '%' ||
                lastChar == '!'
            )
    }

    private fun canCloseBracket(textBefore: String): Boolean {
        val lastChar = textBefore.dropLastWhile { it == ' ' }.lastOrNull() ?: return false
        return lastChar.isDigit() ||
            lastChar.isLetter() ||
            lastChar == ')' ||
            lastChar == ']' ||
            lastChar == 'π' ||
            lastChar == 'φ' ||
            lastChar == '%' ||
            lastChar == '!' ||
            lastChar == '\''
    }

    fun insertText(
        currentText: String,
        cursorIndex: Int,
        toInsert: String,
        applyImplicitMultiplication: Boolean = false,
        config: InputConfig = InputConfig.Default
    ): InputState {
        val safeCursor = if (cursorIndex == -1) currentText.length else cursorIndex.coerceIn(0, currentText.length)
        val trimmedInsert = toInsert.trim()
        val isOperatorInsert = trimmedInsert.length == 1 && isBinaryOperator(trimmedInsert[0])
        val isPostfixInsert = trimmedInsert == "%" || trimmedInsert == "!" || trimmedInsert == "'"

        // Post-evaluation overwrite: starting a new operand replaces the previous result,
        // while pressing an operator or postfix symbol continues from the result.
        if (config.clearOnNextDigit && !isOperatorInsert && !isPostfixInsert) {
            val fresh = if (trimmedInsert == ".") "0." else toInsert
            return InputState(fresh, fresh.length)
        }

        if (currentText in errorStates) {
            val startText = when {
                trimmedInsert == "." -> "0."
                trimmedInsert == "-" -> "-"
                toInsert.any { it.isDigit() || it.isLetter() } || toInsert.endsWith("(") -> toInsert
                else -> config.emptyValue
            }
            return InputState(startText, startText.length)
        }

        val textBefore = currentText.substring(0, safeCursor)
        val textAfter = currentText.substring(safeCursor)
        val textBeforeTrimmed = textBefore.dropLastWhile { it == ' ' }
        val lastCharTrimmed = textBeforeTrimmed.lastOrNull()

        // Prevent invalid % insertion after operator, (, %, ., or when empty (except "0")
        if (toInsert == "%") {
            if (!config.allowPercentage) return InputState(currentText, safeCursor)
            if (currentText != "0" && (lastCharTrimmed == null || isBinaryOperator(lastCharTrimmed) || lastCharTrimmed == '(' || lastCharTrimmed == '%' || lastCharTrimmed == '.')) {
                return InputState(currentText, safeCursor)
            }
        }

        // Prevent invalid ! insertion after operator, (, !, ., or when empty
        if (toInsert == "!") {
            if (lastCharTrimmed == null || isBinaryOperator(lastCharTrimmed) || lastCharTrimmed == '(' || lastCharTrimmed == '!' || lastCharTrimmed == '.') {
                return InputState(currentText, safeCursor)
            }
        }

        // Prevent multiple decimal points in a single number (checking BOTH sides of cursor)
        if (toInsert == ".") {
            if (!config.allowDecimals) return InputState(currentText, safeCursor)
            val beforeNumberSegment = textBeforeTrimmed.takeLastWhile { it.isDigit() || it == '.' }
            val afterNumberSegment = textAfter.takeWhile { it.isDigit() || it == '.' }
            if (beforeNumberSegment.contains('.') || afterNumberSegment.contains('.')) {
                return InputState(currentText, safeCursor)
            }
            if (lastCharTrimmed == null || isBinaryOperator(lastCharTrimmed) || lastCharTrimmed == '(' || lastCharTrimmed == '=') {
                return insertText(currentText, safeCursor, "0.", applyImplicitMultiplication, config)
            }
        }

        val needsImplicit = applyImplicitMultiplication &&
            config.allowImplicitMultiplication &&
            isImplicitMultiplicationNeeded(currentText, safeCursor, config)
        val prefix = if (needsImplicit) "*" else ""
        val finalInsert = "$prefix$toInsert"

        if (config.emptyValue == "0" && currentText == "0" && safeCursor == 1) {
            if (trimmedInsert == ".") {
                return InputState("0.", 2)
            } else if (trimmedInsert == "%" || trimmedInsert == "!") {
                return InputState("0$trimmedInsert", 1 + trimmedInsert.length)
            } else if (isOperatorInsert) {
                return InputState("0$finalInsert", 1 + finalInsert.length)
            } else {
                return InputState(finalInsert, finalInsert.length)
            }
        }

        val sb = StringBuilder(currentText)
        sb.insert(safeCursor, finalInsert)
        val newText = sb.toString()
        val newCursor = safeCursor + finalInsert.length
        return InputState(newText, newCursor)
    }

    fun handleSymbol(
        currentText: String,
        cursorIndex: Int,
        symbol: String,
        config: InputConfig = InputConfig.Default
    ): InputState {
        val safeCursor = if (cursorIndex == -1) currentText.length else cursorIndex.coerceIn(0, currentText.length)
        val trimmedSymbol = symbol.trim()

        // Enforce restricted numeric modes (e.g., Taylor order, Limits target, Hypothesis inputs)
        if (!config.allowOperators) {
            val isDigit = trimmedSymbol.isNotEmpty() && trimmedSymbol.all { it.isDigit() }
            val isDot = trimmedSymbol == "."
            val isMinus = trimmedSymbol == "-"
            val isHex = config.allowHex && (trimmedSymbol == "0x" || (trimmedSymbol.length == 1 && trimmedSymbol[0] in hexChars))
            if (!isDigit && !(isDot && config.allowDecimals) && !(isMinus && config.allowNegative) && !isHex) {
                return InputState(currentText, safeCursor)
            }
            if (isMinus) {
                // Only allow leading unary minus in numeric-only fields
                return if (safeCursor == 0 && !currentText.startsWith("-")) {
                    InputState("-$currentText", 1)
                } else if (currentText.isEmpty() || (config.emptyValue == "0" && currentText == "0")) {
                    InputState("-", 1)
                } else {
                    InputState(currentText, safeCursor)
                }
            }
        }

        if (symbol == "0" && config.emptyValue == "0" && currentText == "0" && !config.clearOnNextDigit) {
            return InputState("0", 1)
        }

        if (currentText in errorStates) {
            val startText = if (trimmedSymbol.length == 1 && isBinaryOperator(trimmedSymbol[0])) {
                if (trimmedSymbol == "-") "-" else "0$symbol"
            } else if (trimmedSymbol == ".") {
                "0."
            } else if (trimmedSymbol == "%") {
                "0%"
            } else {
                symbol
            }
            return InputState(startText, startText.length)
        }

        val textBefore = currentText.substring(0, safeCursor)
        val textAfter = currentText.substring(safeCursor)
        val isNewSymbolOperator = trimmedSymbol.length == 1 && isBinaryOperator(trimmedSymbol[0])

        if (isNewSymbolOperator) {
            val opChar = trimmedSymbol[0]

            val textBeforeTrimmed1 = textBefore.dropLastWhile { it == ' ' }
            val last1 = textBeforeTrimmed1.lastOrNull()

            // Do not allow binary operators (except unary - or +) at start or after '(' or '='
            if (last1 == null || last1 == '(' || last1 == '=') {
                if (opChar != '-' && opChar != '+') {
                    return InputState(currentText, safeCursor)
                }
            }

            if (last1 != null && isBinaryOperator(last1)) {
                val textBeforeTrimmed2 = textBeforeTrimmed1.dropLast(1).dropLastWhile { it == ' ' }
                val last2 = textBeforeTrimmed2.lastOrNull()

                if (isBinaryOperator(last2)) {
                    // Two operators already present (e.g. "5 * -" or "5*-")
                    if (opChar == '-') {
                        return InputState(currentText, safeCursor)
                    } else {
                        val prefix = textBeforeTrimmed2.dropLast(1).dropLastWhile { it == ' ' }
                        val newText = prefix + symbol + textAfter
                        val newCursor = (prefix.length + symbol.length).coerceAtLeast(0)
                        return InputState(newText, newCursor)
                    }
                } else {
                    // One operator present (e.g. "5 + " or "5*")
                    if (opChar == '-') {
                        if (last1 == '-') {
                            return InputState(currentText, safeCursor)
                        } else {
                            val newText = textBeforeTrimmed1 + symbol + textAfter
                            val newCursor = textBeforeTrimmed1.length + symbol.length
                            return InputState(newText, newCursor)
                        }
                    } else {
                        val prefix = textBeforeTrimmed1.dropLast(1).dropLastWhile { it == ' ' }
                        val newText = prefix + symbol + textAfter
                        val newCursor = (prefix.length + symbol.length).coerceAtLeast(0)
                        return InputState(newText, newCursor)
                    }
                }
            }
        }

        val lastChar = if (safeCursor > 0) currentText[safeCursor - 1] else null
        val isDigitOrDot = symbol.isNotEmpty() && symbol.all { it.isDigit() || it == '.' }
        val isLastCharDigitOrDot = lastChar != null && (lastChar.isDigit() || lastChar == '.')
        val isHexToken = config.allowHex && (symbol == "0x" || (symbol.length == 1 && symbol[0] in hexChars))

        val applyImplicit = !isHexToken && (
            (isDigitOrDot && isImplicitMultiplicationNeeded(currentText, safeCursor, config) && !isLastCharDigitOrDot) ||
                (symbol == "(" && isImplicitMultiplicationNeeded(currentText, safeCursor, config))
            )

        return insertText(currentText, safeCursor, symbol, applyImplicitMultiplication = applyImplicit, config = config)
    }

    fun handleVariable(
        currentText: String,
        cursorIndex: Int,
        variableText: String,
        config: InputConfig = InputConfig.Default
    ): InputState {
        return insertText(
            currentText = currentText,
            cursorIndex = cursorIndex,
            toInsert = variableText,
            applyImplicitMultiplication = config.allowImplicitMultiplication,
            config = config
        )
    }

    fun handleBrackets(
        currentText: String,
        cursorIndex: Int,
        config: InputConfig = InputConfig.Default
    ): InputState {
        val safeCursor = if (cursorIndex == -1) currentText.length else cursorIndex.coerceIn(0, currentText.length)
        if (config.clearOnNextDigit) {
            return InputState("(", 1)
        }
        val textBefore = currentText.substring(0, safeCursor)
        val openBracketsBefore = textBefore.count { it == '(' }
        val closedBracketsBefore = textBefore.count { it == ')' }

        return if (openBracketsBefore > closedBracketsBefore && canCloseBracket(textBefore)) {
            insertText(currentText, safeCursor, ")", applyImplicitMultiplication = false, config = config)
        } else {
            insertText(currentText, safeCursor, "(", applyImplicitMultiplication = config.allowImplicitMultiplication, config = config)
        }
    }

    fun handleScientific(
        currentText: String,
        cursorIndex: Int,
        action: CalcButtonAction.Scientific,
        config: InputConfig = InputConfig.Default
    ): InputState {
        val safeCursor = if (cursorIndex == -1) currentText.length else cursorIndex.coerceIn(0, currentText.length)

        if (action.type == ScientificType.FACTORIAL) {
            if (currentText !in errorStates) {
                return insertText(currentText, safeCursor, "!", applyImplicitMultiplication = false, config = config)
            }
            return InputState(currentText, safeCursor)
        }

        val toInsert = when (action.type) {
            ScientificType.SQRT -> "√("
            ScientificType.ASIN -> "asin("
            ScientificType.ACOS -> "acos("
            ScientificType.ATAN -> "atan("
            ScientificType.SINH -> "sinh("
            ScientificType.COSH -> "cosh("
            ScientificType.TANH -> "tanh("
            ScientificType.ASINH -> "asinh("
            ScientificType.ACOSH -> "acosh("
            ScientificType.ATANH -> "atanh("
            ScientificType.LN -> "ln("
            ScientificType.SIN -> "sin("
            ScientificType.COS -> "cos("
            ScientificType.TAN -> "tan("
            ScientificType.LOG -> "log("
            ScientificType.ABS -> "abs("
            else -> "${action.text.lowercase()}("
        }

        return insertText(currentText, safeCursor, toInsert, applyImplicitMultiplication = config.allowImplicitMultiplication, config = config)
    }

    fun handleConstant(
        currentText: String,
        cursorIndex: Int,
        action: CalcButtonAction.Constant,
        config: InputConfig = InputConfig.Default
    ): InputState {
        val safeCursor = if (cursorIndex == -1) currentText.length else cursorIndex.coerceIn(0, currentText.length)
        val toInsert = when (action.type) {
            Constants.PI -> "π"
            Constants.E -> "e"
            Constants.PHI -> "φ"
            Constants.I -> "j"
            Constants.INF -> "∞"
        }

        return insertText(currentText, safeCursor, toInsert, applyImplicitMultiplication = config.allowImplicitMultiplication, config = config)
    }

    fun handleBackspace(
        currentText: String,
        cursorIndex: Int,
        config: InputConfig = InputConfig.Default
    ): InputState {
        if (currentText.isEmpty()) {
            return InputState(config.emptyValue, config.emptyValue.length)
        }
        if (config.emptyValue == "0" && currentText == "0") {
            return InputState("0", 1)
        }
        if (currentText in errorStates) {
            return InputState(config.emptyValue, config.emptyValue.length)
        }

        val safeCursor = if (cursorIndex == -1) currentText.length else cursorIndex.coerceIn(0, currentText.length)
        if (safeCursor == 0) return InputState(currentText, 0)

        val textBefore = currentText.substring(0, safeCursor)
        val textAfter = currentText.substring(safeCursor)

        val matchedToken = backspaceTokens.firstOrNull { textBefore.endsWith(it) }
        val dropCount = matchedToken?.length ?: 1

        val newTextBefore = textBefore.dropLast(dropCount)
        return if (newTextBefore.isEmpty() && textAfter.isEmpty()) {
            InputState(config.emptyValue, config.emptyValue.length)
        } else {
            val newText = newTextBefore + textAfter
            val newCursor = (safeCursor - dropCount).coerceAtLeast(0)
            InputState(newText, newCursor)
        }
    }
}
