package de.appbot

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.appbot.automation.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppBotScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBotScreen() {
    val context = LocalContext.current
    var macros by remember { mutableStateOf(MacroStore.load(context)) }
    var showNewMacro by remember { mutableStateOf(false) }
    var showAddAction by remember { mutableStateOf(false) }
    var macroName by remember { mutableStateOf("") }
    var editingMacroId by remember { mutableStateOf<String?>(null) }
    var actionType by remember { mutableStateOf(ActionType.LAUNCH_APP) }
    var actionValue by remember { mutableStateOf("") }
    var actionMenuExpanded by remember { mutableStateOf(false) }
    var isRecording by remember {
        mutableStateOf(AppBotAccessibilityService.instance?.isRecording == true)
    }
    var status by remember { mutableStateOf("Bereit – alle Daten bleiben auf diesem Gerät.") }

    fun persist(updated: List<Macro>) {
        macros = updated
        MacroStore.save(context, updated)
    }

    MaterialTheme {
        Scaffold(
            topBar = { TopAppBar(title = { Text("AppBot") }) },
            floatingActionButton = {
                FloatingActionButton(onClick = { showNewMacro = true }) { Text("+") }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text("Offline-Automatisierung", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text("Makros werden lokal gespeichert. Für Klick-Aufzeichnung und Wiedergabe muss der AppBot-Bedienungshilfedienst aktiviert sein.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Bedienungshilfe aktivieren")
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Aufzeichnen: Start drücken, die AppBot-App wechselt zum Homescreen. Führe dort die gewünschte Klickfolge aus und öffne AppBot anschließend erneut, um sie zu speichern.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                Text(status, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                if (macros.isEmpty()) {
                    Text("Noch keine Makros. Über + kannst du dein erstes Makro anlegen.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(macros, key = { it.id }) { macro ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(macro.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${macro.actions.size} Aktionen · ${if (macro.enabled) "Aktiv" else "Pausiert"}")
                                    macro.actions.forEachIndexed { index, action ->
                                        val label = when (action.type) {
                                            ActionType.RECORDED_CLICK -> "Klick: ${action.value.ifBlank { action.packageName }}"
                                            else -> "${action.type.name}: ${action.value}"
                                        }
                                        Text("${index + 1}. $label")
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val service = AppBotAccessibilityService.instance
                                            if (service == null) status = "Bitte zuerst AppBot in den Bedienungshilfen aktivieren."
                                            else if (macro.actions.isEmpty()) status = "Dieses Makro enthält noch keine Aktionen."
                                            else {
                                                service.runMacro(macro)
                                                status = "Makro startet am Homescreen: ${macro.name}"
                                            }
                                        }) { Text("Start") }
                                        OutlinedButton(onClick = {
                                            editingMacroId = macro.id
                                            actionType = ActionType.LAUNCH_APP
                                            actionValue = ""
                                            showAddAction = true
                                        }) { Text("Aktion +") }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            val service = AppBotAccessibilityService.instance
                                            if (service == null) {
                                                status = "Bitte zuerst AppBot in den Bedienungshilfen aktivieren."
                                            } else if (service.startRecording()) {
                                                isRecording = true
                                                status = "Aufzeichnung läuft. Führe jetzt deine Klickfolge aus und öffne danach AppBot erneut."
                                            } else {
                                                status = "Aufzeichnung konnte nicht gestartet werden. Läuft bereits ein Makro oder eine Aufzeichnung?"
                                            }
                                        }) { Text("Aufzeichnen") }
                                        OutlinedButton(
                                            enabled = isRecording || AppBotAccessibilityService.instance?.isRecording == true,
                                            onClick = {
                                                val service = AppBotAccessibilityService.instance
                                                val recorded = service?.stopRecording().orEmpty()
                                                isRecording = false
                                                if (recorded.isEmpty()) {
                                                    status = "Keine unterstützten Klicks aufgezeichnet."
                                                } else {
                                                    persist(macros.map { item ->
                                                        if (item.id == macro.id) {
                                                            item.copy(actions = item.actions + recorded)
                                                        } else item
                                                    })
                                                    status = "${recorded.size} Klicks wurden in „${macro.name}“ gespeichert."
                                                }
                                            }
                                        ) { Text("Aufzeichnung speichern") }
                                        OutlinedButton(onClick = {
                                            persist(macros.filterNot { it.id == macro.id })
                                            status = "Makro gelöscht."
                                        }) { Text("Löschen") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showNewMacro) {
            AlertDialog(
                onDismissRequest = { showNewMacro = false },
                title = { Text("Neues Makro") },
                text = {
                    OutlinedTextField(
                        value = macroName,
                        onValueChange = { macroName = it },
                        label = { Text("Name") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (macroName.isNotBlank()) {
                            persist(macros + Macro(name = macroName.trim()))
                            macroName = ""
                            showNewMacro = false
                        }
                    }) { Text("Anlegen") }
                },
                dismissButton = {
                    TextButton(onClick = { showNewMacro = false }) { Text("Abbrechen") }
                }
            )
        }

        if (showAddAction) {
            val hint = when (actionType) {
                ActionType.LAUNCH_APP -> "Paketname, z. B. com.android.settings"
                ActionType.CLICK_TEXT -> "Sichtbarer Text des Elements"
                ActionType.TYPE_TEXT -> "Einzugebender Text"
                ActionType.TAP -> "x,y in Bildschirm-Pixeln, z. B. 540,1200"
                ActionType.SWIPE -> "x,y,x2,y2, z. B. 500,1400,500,400"
                ActionType.WAIT -> "Dauer in Millisekunden, z. B. 1000"
                ActionType.BACK -> "Kein Wert erforderlich"
                ActionType.RECORDED_CLICK -> "Diese Aktion entsteht durch die Aufzeichnungsfunktion."
            }
            AlertDialog(
                onDismissRequest = { showAddAction = false },
                title = { Text("Aktion hinzufügen") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box {
                            OutlinedButton(onClick = { actionMenuExpanded = true }) {
                                Text(actionType.name)
                            }
                            DropdownMenu(
                                expanded = actionMenuExpanded,
                                onDismissRequest = { actionMenuExpanded = false }
                            ) {
                                ActionType.entries.filter { it != ActionType.RECORDED_CLICK }.forEach { type ->
                                    DropdownMenuItem(
                                        text = { Text(type.name) },
                                        onClick = {
                                            actionType = type
                                            actionValue = ""
                                            actionMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (actionType != ActionType.BACK) {
                            OutlinedTextField(
                                value = actionValue,
                                onValueChange = { actionValue = it },
                                label = { Text(hint) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(hint)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val parts = actionValue.split(",").map { it.trim().toFloatOrNull() }
                        val action = when (actionType) {
                            ActionType.TAP -> MacroAction(actionType, actionValue,
                                x = parts.getOrNull(0) ?: 0f, y = parts.getOrNull(1) ?: 0f)
                            ActionType.SWIPE -> MacroAction(actionType, actionValue,
                                x = parts.getOrNull(0) ?: 0f, y = parts.getOrNull(1) ?: 0f,
                                x2 = parts.getOrNull(2) ?: 0f, y2 = parts.getOrNull(3) ?: 0f)
                            ActionType.WAIT -> MacroAction(actionType, actionValue,
                                durationMs = actionValue.toLongOrNull() ?: 1000L)
                            else -> MacroAction(actionType, actionValue)
                        }
                        val targetId = editingMacroId
                        if (targetId != null) {
                            persist(macros.map { macro ->
                                if (macro.id == targetId) macro.copy(actions = macro.actions + action)
                                else macro
                            })
                            status = "Aktion hinzugefügt."
                        }
                        showAddAction = false
                    }) { Text("Hinzufügen") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddAction = false }) { Text("Abbrechen") }
                }
            )
        }
    }
}
