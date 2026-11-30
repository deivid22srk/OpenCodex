package app.opencodex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.opencodex.R
import app.opencodex.customize.CustomizeSource
import app.opencodex.customize.CustomizeToast
import app.opencodex.customize.CustomizeViewModel
import app.opencodex.ui.components.OcCard
import app.opencodex.ui.components.OcChip
import app.opencodex.ui.components.OcTopBar
import app.opencodex.ui.components.OcTextField
import app.opencodex.ui.components.SecondaryButton
import app.opencodex.ui.components.SectionHeader
import app.opencodex.ui.theme.OCColors
import app.opencodex.ui.theme.OCSpace
import app.opencodex.ui.theme.OCType
import app.opencodex.ui.theme.OCWindow

/**
 * "Customize" do Codex Desktop: skills, plugins de marketplace e hooks —
 * consumidos do `CustomizeViewModel` (métodos reais do `codex app-server`,
 * com fallback de `SKILL.md` em disco). Sem chamadas de rede fora do runtime.
 */
@Composable
fun CustomizeScreen(
    vm: CustomizeViewModel,
    onBack: () -> Unit,
) {
    val c = OCColors.current
    val skills by vm.skills.collectAsStateWithLifecycle()
    val plugins by vm.plugins.collectAsStateWithLifecycle()
    val hooks by vm.hooks.collectAsStateWithLifecycle()
    val source by vm.skillsSource.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()

    var skillQuery by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var pluginQuery by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }

    LaunchedEffect(Unit) { vm.load() }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        OcTopBar(
            title = stringResource(R.string.oc_cz_title),
            subtitle = when (source) {
                CustomizeSource.APP_SERVER -> stringResource(R.string.oc_cz_source_server)
                CustomizeSource.DISK_FALLBACK -> stringResource(R.string.oc_cz_source_disk)
            },
            onBack = onBack,
        )
        androidx.compose.foundation.layout.Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = OCWindow.contentMax).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = OCSpace.xs,
                    bottom = OCSpace.section,
                ),
                verticalArrangement = Arrangement.spacedBy(OCSpace.xs),
            ) {
                toast?.let { message ->
                    item(key = "cz-toast") {
                        val text = when (message) {
                            is CustomizeToast.Installed ->
                                stringResource(R.string.oc_cz_installed, message.plugin.displayName)
                            is CustomizeToast.Uninstalled ->
                                stringResource(R.string.oc_cz_uninstalled, message.plugin.displayName)
                            is CustomizeToast.OperationFailed ->
                                stringResource(
                                    R.string.oc_cz_failed,
                                    stringResource(
                                        R.string.oc_cz_generic_error,
                                    ),
                                )
                        }
                        OcCard(Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.xxs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text, style = OCType.bodySmall, color = c.text, modifier = Modifier.weight(1f))
                                SecondaryButton(stringResource(R.string.oc_cz_dismiss)) { vm.dismissToast() }
                            }
                        }
                    }
                }

                item(key = "cz-skills-header") { SectionHeader(stringResource(R.string.oc_cz_tab_skills)) }
                item(key = "cz-skills-search") {
                    OcTextField(
                        value = skillQuery,
                        onValueChange = { skillQuery = it },
                        label = stringResource(R.string.oc_cz_search_skills),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl),
                    )
                }
                val filteredSkills = vm.filteredSkills(skillQuery)
                if (filteredSkills.isEmpty()) {
                    item(key = "cz-skills-empty") {
                        EmptyHint(
                            stringResource(R.string.oc_cz_skills_empty_title),
                            stringResource(R.string.oc_cz_skills_empty_message, "~/.codex/skills"),
                        )
                    }
                } else {
                    items(filteredSkills, key = { "skill-${it.id}" }) { skill ->
                        OcCard(Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.xxs)) {
                            Column(Modifier.padding(OCSpace.md)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        skill.displayName ?: skill.name,
                                        style = OCType.titleSmall,
                                        color = c.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OcChip(label = skill.scope.toString().lowercase(), selected = false)
                                }
                                skill.description.takeIf { it.isNotBlank() }?.let {
                                    Spacer(Modifier.height(OCSpace.xxs))
                                    Text(it, style = OCType.bodySmall, color = c.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                item(key = "cz-plugins-header") { SectionHeader(stringResource(R.string.oc_cz_tab_plugins)) }
                item(key = "cz-plugins-search") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OCSpace.sm),
                    ) {
                        OcTextField(
                            value = pluginQuery,
                            onValueChange = { pluginQuery = it; vm.search(it) },
                            label = stringResource(R.string.oc_cz_search_plugins),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(stringResource(R.string.oc_cz_refresh), enabled = !busy) {
                            vm.load(force = true)
                        }
                    }
                }
                val visiblePlugins = vm.filteredPlugins(pluginQuery)
                if (visiblePlugins.isEmpty() && !busy) {
                    item(key = "cz-plugins-empty") {
                        EmptyHint(
                            stringResource(R.string.oc_cz_plugins_empty_title),
                            stringResource(R.string.oc_cz_plugins_empty_message),
                        )
                    }
                } else {
                    items(visiblePlugins, key = { "plugin-${it.id}" }) { plugin ->
                        OcCard(Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.xxs)) {
                            Column(Modifier.padding(OCSpace.md)) {
                                Text(plugin.displayName.orEmpty(), style = OCType.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                plugin.description?.takeIf { it.isNotBlank() }?.let {
                                    Spacer(Modifier.height(OCSpace.xxs))
                                    Text(it, style = OCType.bodySmall, color = c.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(OCSpace.sm))
                                Row(horizontalArrangement = Arrangement.spacedBy(OCSpace.sm)) {
                                    if (plugin.installed) {
                                        SecondaryButton(stringResource(R.string.oc_cz_uninstall)) { vm.uninstall(plugin) }
                                    } else if (plugin.canInstall) {
                                        SecondaryButton(stringResource(R.string.oc_cz_install)) { vm.install(plugin) }
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "cz-hooks-header") { SectionHeader(stringResource(R.string.oc_cz_tab_hooks)) }
                if (hooks.isEmpty()) {
                    item(key = "cz-hooks-empty") {
                        EmptyHint(
                            stringResource(R.string.oc_cz_hooks_empty_title),
                            stringResource(R.string.oc_cz_hooks_empty_message),
                        )
                    }
                } else {
                    items(hooks, key = { "hook-${it.key}" }) { hook ->
                        OcCard(Modifier.padding(horizontal = OCSpace.xl, vertical = OCSpace.xxs)) {
                            Row {
                                Text(hook.key, style = OCType.labelMedium, color = c.text, modifier = Modifier.weight(1f))
                                Text(hook.eventName, style = OCType.caption, color = c.textFaint)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(title: String, message: String) {
    val c = OCColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = OCSpace.xl, vertical = OCSpace.md)) {
        Text(title, style = OCType.titleSmall, color = c.text)
        Spacer(Modifier.height(OCSpace.xxs))
        Text(message, style = OCType.bodySmall, color = c.textMuted)
    }
}