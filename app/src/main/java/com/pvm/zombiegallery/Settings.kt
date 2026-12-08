package com.pvm.zombiegallery

import androidx.appcompat.app.AlertDialog
import java.io.File

// Menú del engranaje: protección, carpetas por fila y espacio entre portadas.
object Settings {

    fun open(act: MainActivity, all: List<MediaItem>, onChanged: () -> Unit) {
        val app = App.inst
        val items = arrayOf(
            "Configurar protección…",
            "Carpetas por fila: ${app.folderCols()}",
            "Espacio entre portadas: " + if (app.folderGap()) "sí" else "no"
        )
        AlertDialog.Builder(act)
            .setTitle("Opciones")
            .setItems(items) { _, w ->
                when (w) {
                    0 -> protectionMenu(act, all, onChanged)
                    1 -> columnsDialog(act, onChanged)
                    else -> gapDialog(act, onChanged)
                }
            }
            .setNegativeButton("Cerrar", null)
            .create().showZ()
    }

    // ---- Carpetas por fila ----
    private fun columnsDialog(act: MainActivity, onChanged: () -> Unit) {
        val app = App.inst
        val labels = Array(6) { i -> if (i == 0) "1 carpeta por fila" else "${i + 1} carpetas por fila" }
        AlertDialog.Builder(act)
            .setTitle("Carpetas por fila")
            .setSingleChoiceItems(labels, app.folderCols() - 1) { d, which ->
                app.setFolderCols(which + 1)
                d.dismiss()
                onChanged()
            }
            .setNegativeButton("Cancelar", null)
            .create().showZ()
    }

    // ---- Espacio negro entre portadas ----
    private fun gapDialog(act: MainActivity, onChanged: () -> Unit) {
        val app = App.inst
        AlertDialog.Builder(act)
            .setTitle("Espacio entre portadas")
            .setSingleChoiceItems(arrayOf("Con espacio", "Sin espacio"), if (app.folderGap()) 0 else 1) { d, which ->
                app.setFolderGap(which == 0)
                d.dismiss()
                onChanged()
            }
            .setNegativeButton("Cancelar", null)
            .create().showZ()
    }

    // ---- Protección ----
    private fun protectionMenu(act: MainActivity, all: List<MediaItem>, onChanged: () -> Unit) {
        val items = arrayOf("Cambiar contraseña", "Proteger carpetas…", "Desproteger carpetas…")
        AlertDialog.Builder(act)
            .setTitle("Protección")
            .setItems(items) { _, w ->
                when (w) {
                    0 -> changePassword(act)
                    1 -> protect(act, all, onChanged)
                    else -> unprotect(act, all, onChanged)
                }
            }
            .setNegativeButton("Cerrar", null)
            .create().showZ()
    }

    // Pide la contraseña anterior y despues la nueva.
    private fun changePassword(act: MainActivity) {
        val app = App.inst
        if (!app.hasPassword()) {
            Z.createPassword(act) {}
            return
        }
        Z.verifyPassword(act, "Contraseña anterior") {
            Z.createPassword(act) {}
        }
    }

    private fun label(f: FolderItem): String {
        val parent = File(f.dir).parentFile?.name ?: ""
        return "${f.name}  —  $parent  (${f.count})"
    }

    // Lista con tildes para elegir varias carpetas.
    private fun pickMany(
        act: MainActivity, title: String, okText: String, labels: List<String>,
        onOk: (List<Int>) -> Unit
    ) {
        val checked = BooleanArray(labels.size)
        AlertDialog.Builder(act)
            .setTitle(title)
            .setMultiChoiceItems(labels.toTypedArray(), checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton(okText) { _, _ ->
                val chosen = checked.indices.filter { checked[it] }
                if (chosen.isEmpty()) Z.toast(act, "No elegiste ninguna") else onOk(chosen)
            }
            .setNegativeButton("Cancelar", null)
            .create().showZ()
    }

    private fun protect(act: MainActivity, all: List<MediaItem>, onChanged: () -> Unit) {
        val app = App.inst
        if (!app.hasPassword()) {
            // Primero se crea la contraseña y despues se eligen las carpetas.
            Z.createPassword(act) { protect(act, all, onChanged) }
            return
        }
        val hidden = app.hiddenFolders()
        val folders = Repo.folders(all, hidden)
            .filter { !it.hidden }
            .sortedBy { it.name.lowercase() }
        if (folders.isEmpty()) {
            Z.toast(act, "No hay carpetas para proteger")
            return
        }
        pickMany(act, "Proteger carpetas", "Proteger", folders.map { label(it) }) { idx ->
            for (i in idx) app.setHidden(folders[i].dir, true)
            Z.toast(act, if (idx.size == 1) "1 carpeta protegida" else "${idx.size} carpetas protegidas")
            onChanged()
        }
    }

    private fun unprotect(act: MainActivity, all: List<MediaItem>, onChanged: () -> Unit) {
        val app = App.inst
        // Para desproteger hay que saber la contraseña (salvo que ya se haya ingresado en esta sesión).
        if (app.hasPassword() && !app.unlocked) {
            Z.verifyPassword(act, "Contraseña") { chooseToUnprotect(act, all, onChanged) }
        } else {
            chooseToUnprotect(act, all, onChanged)
        }
    }

    private fun chooseToUnprotect(act: MainActivity, all: List<MediaItem>, onChanged: () -> Unit) {
        val app = App.inst
        val counts = all.groupBy { it.dir }.mapValues { it.value.size }
        val dirs = app.hiddenFolders().filter { File(it).isDirectory }.sortedBy { File(it).name.lowercase() }
        if (dirs.isEmpty()) {
            Z.toast(act, "No hay carpetas protegidas")
            return
        }
        val labels = dirs.map { d ->
            val f = File(d)
            "${f.name}  —  ${f.parentFile?.name ?: ""}  (${counts[d] ?: 0})"
        }
        pickMany(act, "Desproteger carpetas", "Desproteger", labels) { idx ->
            for (i in idx) app.setHidden(dirs[i], false)
            Z.toast(act, if (idx.size == 1) "1 carpeta desprotegida" else "${idx.size} carpetas desprotegidas")
            onChanged()
        }
    }
}
