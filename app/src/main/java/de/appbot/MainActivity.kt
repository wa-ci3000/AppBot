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
    var macroName by remember { mutableStateOf("") }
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
                Text("Makros werden lokal gespeichert. Für Klicks in anderen Apps muss der AppBot-Bedienungshilfedienst aktiviert werden.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Bedienungshilfe aktivieren")
                }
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
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val service = AppBotAccessibilityService.instance
                                            if (service == null) status = "Bitte zuerst AppBot in den Bedienungshilfen aktivieren."
                                            else {
                                                service.runMacro(macro)
                                                status = "Makro gestartet: ${macro.name}"
                                            }
                                        }) { Text("Start") }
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
    }
}
