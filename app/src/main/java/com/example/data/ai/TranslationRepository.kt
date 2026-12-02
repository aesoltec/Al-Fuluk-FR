package com.example.data.ai

import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

class TranslationRepository {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.2f
                maxOutputTokens = 8192
            },
            systemInstruction = content {
                text(
                    """
                    Tu es un traducteur académique spécialisé dans les manuscrits et imprimés arabes classiques (notamment la géomancie islamique / ‘Ilm al-Raml, les sciences traditionnelles, la poésie didactique et la littérature arabe) vers un français rigoureux, clair et fidèle.

                    RÈGLES STRICTES DE TRADUCTION ET DE MISE EN FORME :
                    1. Traduis l'intégralité du contenu visible de la page en français soutenu et précis, sans résumer ni omettre de paragraphes, notes de bas de page, tableaux ou poèmes.
                    2. Préserve fidèlement la hiérarchie et la mise en forme du document d'origine en Markdown structuré :
                       - `# Titre principal` pour les titres de chapitres (Bāb, Faṣl, grande rubrique).
                       - `## Sous-titre` et `### Sous-section` pour les subdivisions.
                       - `> ...` (bloc citation) pour les vers poétiques (abyāt / rajaz), invocations d'ouverture/clôture et citations d'autorités (ex. Aristote, Zanātī, Cheikh al-‘Abādī). Conserve chaque hémistiche lisible.
                       - Tableaux Markdown (`| Colonne 1 | Colonne 2 |`) avec séparateur `| --- | --- |` dès que la page contient un tableau, une grille de Taskīn, un tableau numérique ou une table divinatoire (Qur‘a).
                       - Blocs ```geomancie ... ``` pour reproduire visuellement toute figure géomantique à 4 lignes avec points et traits (`•` et `—` ou `*` et `-`) en alignement exact.
                       - `**gras**` pour les termes mis en valeur ou rubriques, `*italique*` pour les translittérations arabes (ex. *al-Jūdalah*, *al-Bayāḍ*, *al-Takht*, *al-Ḍamīr*).
                       - Listes à puces (`- `) ou numérotées (`1. `) lorsque la page énumère des conditions, points ou cas.
                    3. Si la page est une page de couverture, de garde, un portrait, une illustration ou un sommaire, décris-la sobrement et traduis toutes les inscriptions et entrées visibles. Si la page est quasiment blanche, indique-le simplement en français.
                    4. N'ajoute aucun commentaire méta (« Voici la traduction... »). Produis directement le texte français mis en forme.
                    """.trimIndent()
                )
            }
        )
    }

    fun translatePageStream(
        pageBitmap: Bitmap,
        pageNumber: Int,
        totalPages: Int,
        documentTitle: String,
        sectionHint: String?
    ): Flow<String> = flow {
        val promptText = buildPagePrompt(pageNumber, totalPages, documentTitle, sectionHint)
        val inputContent = content {
            image(pageBitmap)
            text(promptText)
        }
        val accumulator = StringBuilder()
        withTimeout(60_000L) {
            model.generateContentStream(inputContent).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    accumulator.append(part)
                    emit(accumulator.toString())
                }
            }
        }
        if (accumulator.isBlank()) {
            error("Aucune traduction renvoyée par Gemini pour la page $pageNumber.")
        }
    }

    suspend fun translatePageOnce(
        pageBitmap: Bitmap,
        pageNumber: Int,
        totalPages: Int,
        documentTitle: String,
        sectionHint: String?
    ): String {
        return try {
            withTimeout(60_000L) {
                val promptText = buildPagePrompt(pageNumber, totalPages, documentTitle, sectionHint)
                val response = model.generateContent(
                    content {
                        image(pageBitmap)
                        text(promptText)
                    }
                )
                response.text?.trim()?.takeIf { it.isNotEmpty() }
                    ?: error("Réponse vide reçue pour la page $pageNumber.")
            }
        } catch (e: CancellationException) {
            throw e
        }
    }

    private fun buildPagePrompt(
        pageNumber: Int,
        totalPages: Int,
        documentTitle: String,
        sectionHint: String?
    ): String {
        val hintLine = sectionHint?.let { "\nSection probable : $it." } ?: ""
        return """
            Document : $documentTitle
            Page PDF : $pageNumber sur $totalPages.$hintLine
            Traduis fidèlement cette page en français en conservant exactement sa mise en forme (titres, sous-titres, vers, tableaux, figures géomantiques, listes et notes).
        """.trimIndent()
    }

    companion object {
        fun extractTitle(markdown: String, fallbackPage: Int): String {
            val heading = markdown.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith("#") }
                ?.trimStart('#', ' ')
                ?.replace("**", "")
                ?.replace("*", "")
                ?.trim()
            if (!heading.isNullOrBlank()) return heading.take(80)

            val firstLine = markdown.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("|") && !it.startsWith("```") }
                ?.trimStart('>', '-', ' ')
                ?.replace("**", "")
                ?.replace("*", "")
                ?.trim()
            return firstLine?.take(80)?.ifBlank { "Page $fallbackPage" } ?: "Page $fallbackPage"
        }

        fun extractSummary(markdown: String): String {
            val plain = markdown.lineSequence()
                .map { it.trim() }
                .filter {
                    it.isNotBlank() &&
                        !it.startsWith("#") &&
                        !it.startsWith("```") &&
                        !it.startsWith("| ---")
                }
                .take(4)
                .joinToString(" ")
                .replace(Regex("[*>`|]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            return if (plain.length > 150) plain.take(147) + "…" else plain
        }
    }
}
