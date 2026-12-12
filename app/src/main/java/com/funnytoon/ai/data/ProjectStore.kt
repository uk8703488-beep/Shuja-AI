package com.funnytoon.ai.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import com.funnytoon.ai.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Saves projects as small JSON files inside the app's private storage. No internet, no account. */
class ProjectStore(private val context: Context) {
    private val dir = File(context.filesDir, "projects").apply { mkdirs() }

    fun list(): List<Project> =
        dir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { f -> runCatching { fromJson(JSONObject(f.readText())) }.getOrNull() }
            ?.sortedByDescending { it.updatedAt } ?: emptyList()

    fun load(id: String): Project? =
        runCatching { fromJson(JSONObject(File(dir, "$id.json").readText())) }.getOrNull()

    fun save(p: Project) {
        File(dir, "${p.id}.json").writeText(toJson(p).toString())
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
    }

    fun create(toon: Toon = Toon.CAT): Project {
        val p = Project(
            scenes = listOf(
                Scene(left = toon, caption = "Once upon a time...", dialogue = "Hello! I am ${toon.label}!")
            )
        )
        save(p)
        return p
    }

    // ---- JSON helpers ----
    private inline fun <reified T : Enum<T>> enumOr(name: String?, def: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: def

    private fun toonOrNull(name: String?): Toon? = Toon.values().firstOrNull { it.name == name }

    private fun toJson(p: Project) = JSONObject().apply {
        put("id", p.id); put("name", p.name); put("updatedAt", p.updatedAt)
        put("musicPath", p.musicPath ?: ""); put("musicName", p.musicName ?: "")
        put("scenes", JSONArray().apply {
            p.scenes.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("bg", s.bg.name)
                    put("left", s.left?.name ?: ""); put("right", s.right?.name ?: "")
                    put("caption", s.caption); put("dialogue", s.dialogue)
                    put("speaker", s.speaker); put("durationMs", s.durationMs)
                    put("anim", s.anim.name); put("transition", s.transition.name)
                    put("sfx", s.sfx.name); put("voicePath", s.voicePath ?: "")
                    put("useTts", s.useTts)
                })
            }
        })
    }

    private fun fromJson(o: JSONObject): Project {
        val arr = o.getJSONArray("scenes")
        val scenes = (0 until arr.length()).map { i ->
            val s = arr.getJSONObject(i)
            Scene(
                id = s.optString("id", UUID.randomUUID().toString()),
                bg = enumOr(s.optString("bg"), Bg.SKY),
                left = toonOrNull(s.optString("left")),
                right = toonOrNull(s.optString("right")),
                caption = s.optString("caption"),
                dialogue = s.optString("dialogue"),
                speaker = s.optInt("speaker", 0),
                durationMs = s.optInt("durationMs", 4000),
                anim = enumOr(s.optString("anim"), Anim.BOUNCE),
                transition = enumOr(s.optString("transition"), Transition.FADE),
                sfx = enumOr(s.optString("sfx"), Sfx.NONE),
                voicePath = s.optString("voicePath").ifBlank { null },
                useTts = s.optBoolean("useTts", true)
            )
        }
        return Project(
            id = o.getString("id"), name = o.optString("name", "My Cartoon"),
            scenes = if (scenes.isEmpty()) listOf(Scene()) else scenes,
            musicPath = o.optString("musicPath").ifBlank { null },
            musicName = o.optString("musicName").ifBlank { null },
            updatedAt = o.optLong("updatedAt", 0L)
        )
    }
}

/** Where exported videos live + share/open helpers. */
object FileActions {
    fun videosDir(context: Context): File {
        val d = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "movies")
        d.mkdirs()
        return d
    }

    fun listVideos(context: Context): List<File> =
        videosDir(context).listFiles { f -> f.extension.equals("mp4", true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    private fun uriFor(context: Context, file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun share(context: Context, file: File) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uriFor(context, file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share your cartoon"))
    }

    fun open(context: Context, file: File) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uriFor(context, file), "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No video player app found on this phone.", Toast.LENGTH_LONG).show()
        }
    }
}
