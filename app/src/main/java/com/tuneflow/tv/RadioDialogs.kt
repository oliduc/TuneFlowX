package com.tuneflow.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.tuneflow.core.design.TuneFlowActionSurface
import com.tuneflow.core.design.TuneFlowShapes
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.radio.RadioFilter
import java.util.Locale

@Composable
internal fun RadioDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clip(TuneFlowShapes.container)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(TuneFlowSpacing.m),
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            content()
        }
    }
}

/** A text field that the arrows of a remote control can leave. */
@Composable
private fun RadioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onDone: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        shape = TuneFlowShapes.field,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier =
            Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event ->
                    val direction =
                        when (event.key) {
                            Key.DirectionUp -> FocusDirection.Up
                            Key.DirectionDown -> FocusDirection.Down
                            else -> null
                        }
                    if (direction == null || event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        focusManager.moveFocus(direction)
                    }
                },
    )
}

@Composable
internal fun RadioButtonLabel(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    selected: Boolean = false,
    maxLines: Int = 1,
) {
    TuneFlowActionSurface(
        onClick = onClick,
        modifier = modifier,
        accent = accent,
        selected = selected,
        shape = CircleShape,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = maxLines,
        )
    }
}

@Composable
internal fun RadioAddressDialog(
    addition: RadioAddition,
    onAdd: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var address by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    RadioDialog(title = tr("Add by address"), onDismiss = onDismiss) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.s),
        ) {
            Text(
                text = tr("The address of a radio stream, or of a list of radios."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RadioTextField(address, { address = it }, tr("Address")) { onAdd(address, name) }
            RadioTextField(name, { name = it }, tr("Name (optional)")) { onAdd(address, name) }
            if (addition.error != null) {
                Text(tr(addition.error), color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
                RadioButtonLabel(tr(if (addition.busy) "Searching…" else "Add"), { onAdd(address, name) }, accent = true)
                RadioButtonLabel(tr("Cancel"), onDismiss)
            }
        }
    }
}

@Composable
internal fun RadioNameDialog(
    current: String,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(current) }
    RadioDialog(title = tr("Search a radio"), onDismiss = onDismiss) {
        RadioTextField(name, { name = it }, tr("Radio name")) { onSearch(name) }
        Row(horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
            RadioButtonLabel(tr("Search"), { onSearch(name) }, accent = true)
            RadioButtonLabel(tr("Cancel"), onDismiss)
        }
    }
}

/** The name shown for a value of the directory: countries are written in the language in use. */
internal fun radioFilterLabel(
    filter: RadioFilter,
    value: String,
    locale: Locale,
): String =
    if (filter == RadioFilter.Country) {
        Locale("", value).getDisplayCountry(locale).ifBlank { value }
    } else {
        value.replaceFirstChar { it.titlecase(locale) }
    }

@Composable
@Suppress("CyclomaticComplexMethod")
internal fun RadioFilterDialog(
    picker: RadioFilterPicker,
    locale: Locale,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val (title, all) =
        when (picker.filter) {
            RadioFilter.Country -> "Country" to "All countries"
            RadioFilter.Language -> "Language" to "All languages"
            RadioFilter.Genre -> "Genre" to "All genres"
        }
    val choices =
        picker.values
            .map { it.value to radioFilterLabel(picker.filter, it.value, locale) }
            .let { named -> if (picker.filter == RadioFilter.Country) named.sortedBy { it.second } else named }
            .filter { it.second.contains(typed.trim(), ignoreCase = true) }
    RadioDialog(title = tr(title), onDismiss = onDismiss) {
        RadioTextField(typed, { typed = it }, tr("Filter the list")) {}
        when {
            picker.loading -> Text(tr("Loading…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            picker.failed -> Text(tr("The radio directory cannot be reached."), color = MaterialTheme.colorScheme.error)
        }
        LazyColumn(
            modifier = Modifier.heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xxs),
        ) {
            item(key = "all") { RadioButtonLabel(tr(all), { onChoose("") }, Modifier.fillMaxWidth()) }
            items(choices, key = { it.first }) { (value, label) ->
                RadioButtonLabel(label, { onChoose(value) }, Modifier.fillMaxWidth())
            }
        }
        RadioButtonLabel(tr("Cancel"), onDismiss)
    }
}
