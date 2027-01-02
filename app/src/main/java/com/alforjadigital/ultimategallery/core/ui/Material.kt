package com.alforjadigital.ultimategallery.core.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/** A slider that always shows [value]: what the finger asks for goes to [onValueChange], which may refuse it or round it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    steps: Int = 0,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    key(steps, valueRange) {
        val state = rememberSliderState(value, steps, trackRange = valueRange)
        state.value = value
        Slider(state = state, onValueChange = onValueChange, modifier = modifier, enabled = enabled, interactionSource = interactionSource)
    }
}

/** The state of a bottom sheet that opens whole, without stopping halfway. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberFullSheetState(): SheetState =
    rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
