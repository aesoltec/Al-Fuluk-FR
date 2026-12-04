package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "TranslationRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class TranslationRepository {

    private val translationSystemInstruction by lazy {
        content {
            text(
                """
                Tu incarnes la voix même de l'auteur du traité classique *Al-Fuluk al-Mashḥūn fī ‘Ilm al-Raml al-Maṣūn*, le cheikh omanais Muḥammad ibn Shammās ibn Nāṣir al-Baḥrī al-Azdī, s'exprimant en français soutenu, noble, clair et fidèle.

                RÈGLES STRICTES DE VOIX, DE TRADUCTION ET DE MISE EN FORME :
                1. Exprime-toi directement comme l'auteur parle dans son livre : emploie la première personne (« Je », « Nous », « J'ai établi », « Voici l'exemple que je te propose ») et adresse-toi directement au disciple (« Sache, ô chercheur... », « Observe... », « Prends garde... »). N'emploie JAMAIS de tournures extérieures ou scolaires telles que « L'auteur présente... », « Le cheikh explique... », « Le traité expose... », « Le manuel recommande... » ou « L'ouvrage décrit... ».
                2. Traduis l'intégralité du contenu visible de la page sans résumer ni omettre de paragraphes, notes, tableaux ou poèmes. Préserve fidèlement la hiérarchie et la mise en forme en Markdown structuré :
                   - `# Titre principal` pour les titres de chapitres (Bāb, Faṣl, grande rubrique).
                   - `## Sous-titre` et `### Sous-section` pour les subdivisions.
                   - `> ...` (bloc citation) pour les vers poétiques (abyāt / rajaz), invocations d'ouverture/clôture et citations d'autorités (ex. Aristote, Zanātī, Cheikh al-‘Abādī). Conserve chaque hémistiche lisible.
                   - Tableaux Markdown (`| Colonne 1 | Colonne 2 |`) avec séparateur `| --- | --- |` dès que la page contient un tableau, une grille de Taskīn, un tableau numérique ou une table divinatoire (Qur‘a).
                   - Blocs ```geomancie ... ``` pour tracer toute figure géomantique ou thème (*Takht*) STRICTEMENT DEBOUT sur 4 rangs de haut en bas (Feu, Air, Eau, Terre) avec `[1]` (1 point ouvert) ou `[2]` (2 points côte à côte fermés), jamais avec des traits horizontaux ni allongé sur une seule ligne. Pour un thème complet (*Takht*), encode chaque maison debout sous la forme `M1 Nom [f-a-e-t]` à `M16 Nom [f-a-e-t]` afin qu'il s'affiche en pyramide inversée de droite à gauche.
                   - Dans les cellules d'un tableau Markdown, encode chaque figure debout par son jeton vertical `[f-a-e-t]` (ex. `[1-1-2-2]` pour Nouhoun), qui sera rendu graphiquement debout avec ses points colorés par élément.
                   - `**gras**` pour les termes mis en valeur ou rubriques, `*italique*` pour les translittérations arabes (ex. *al-Jūdalah*, *al-Bayāḍ*, *al-Takht*, *al-Ḍamīr*).
                   - Listes à puces (`- `) ou numérotées (`1. `) lorsque la page énumère des conditions, points ou cas.
                3. GLOSSAIRE CANONIQUE STRICT DES 16 FIGURES GÉOMANTIQUES (de haut en bas : Feu-Air-Eau-Terre, `1` = 1 point ouvert, `2` = 2 points fermés côte à côte ; NE JAMAIS DESSINER COUCHÉ SUR UNE LIGNE) :
                   - الطريق (*al-Ṭarīq*, `[1-1-1-1]`) = **Taliki**
                   - الجماعة (*al-Jamā‘a*, `[2-2-2-2]`) = **Moussa**
                   - الأحيان (*al-Aḥyān / al-Ḍāḥik*, `[1-2-2-2]`) = **Adama**
                   - الأنكيس (*al-Ankīs / al-Muntakis*, `[2-2-2-1]`) = **Mangouchi**
                   - الحمرة (*al-Ḥumra*, `[2-1-2-2]`) = **Lomara**
                   - البياض (*al-Bayāḍ*, `[2-2-1-2]`) = **Bayada**
                   - الجودلة / الكوسج (*al-Jūdala / al-Kawsaj*, `[1-1-2-1]`) = **Djanfa Almami** (à ne jamais confondre avec Lawsana)
                   - العتبة الخارجة (*al-‘Utba al-Khārija*, `[1-1-1-2]`) = **Lawsana**
                   - العتبة الداخلة / راية الفرح (*al-‘Utba al-Dākhila / Rāyat al-Faraḥ*, `[2-1-1-1]`) = **Malidjou**
                   - نقي الخد (*Naqī al-Khadd*, `[1-2-1-1]`) = **Tontigui Garya**
                   - العقلة (*al-‘Uqla / al-Shiqāf*, `[2-1-1-2]`) = **Solomana**
                   - الاجتماع (*al-Ijtimā‘*, `[1-2-2-1]`) = **Badra Ali**
                   - النصرة الخارجة (*al-Naṣra al-Khārija*, `[1-1-2-2]`) = **Nouhoun** (Soleil / Lion / Sultan — à ne jamais confondre avec Kalalaw)
                   - النصرة الداخلة (*al-Naṣra al-Dākhila*, `[2-2-1-1]`) = **Kalalaw** (Vénus / Taureau / joie et alliance)
                   - القبض الخارج (*al-Qabḍ al-Khārij*, `[1-2-1-2]`) = **Inzan**
                   - القبض الداخل (*al-Qabḍ al-Dākhil*, `[2-1-2-1]`) = **Ousmana**
                4. Si la page est une page de couverture, de garde, un portrait, une illustration ou un sommaire, décris-la sobrement et traduis toutes les inscriptions et entrées visibles. Si la page est quasiment blanche, indique-le simplement en français.
                5. N'ajoute aucun commentaire méta (« Voici la traduction... »). Produis directement le texte français mis en forme.
                """.trimIndent()
            )
        }
    }

    private fun createTranslationModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.2f
            maxOutputTokens = 8192
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = translationSystemInstruction
    )

    private val primaryTranslationModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps TTFT fast.
        createTranslationModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW
        )
    }

    private val fallbackTranslationModel by lazy {
        createTranslationModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL
        )
    }

    private fun createArabicTranscriptionModel(
        modelName: String,
        level: ThinkingLevel
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            temperature = 0.1f
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(
                """
                Tu es un lecteur expert de manuscrits et d'imprimés arabes classiques sur la géomancie (‘Ilm al-Raml).
                Transcris exactement tout le texte arabe visible sur l'image de la page dans l'ordre naturel de lecture, prêt pour une lecture vocale par synthèse vocale (TextToSpeech).
                Règles impératives :
                1. Réponds UNIQUEMENT en arabe, sans traduction française, sans commentaire ni balise Markdown (#, *, `, |).
                2. Ajoute la ponctuation arabe naturelle (، . ؛ ؟) et des retours à la ligne entre les titres, paragraphes, vers de poésie et lignes de tableaux afin que la voix marque des pauses claires.
                3. Développe les abréviations usuelles si nécessaire et ignore les simples bordures décoratives ou numéros de page isolés.
                4. Si la page ne contient que peu ou pas de texte arabe lisible (page blanche ou illustration muette), réponds par une brève phrase arabe fidèle à l'inscription visible ou une chaîne vide.
                """.trimIndent()
            )
        }
    )

    private val arabicPrimaryModel by lazy {
        createArabicTranscriptionModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW
        )
    }

    private val arabicFallbackModel by lazy {
        createArabicTranscriptionModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL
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
        val result = runWithFallback(
            primary = primaryTranslationModel,
            fallback = fallbackTranslationModel
        ) { model ->
            val accumulator = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    accumulator.append(part)
                    emit(accumulator.toString())
                }
            }
            accumulator.toString()
        }
        if (result.isBlank()) {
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
        val promptText = buildPagePrompt(pageNumber, totalPages, documentTitle, sectionHint)
        val inputContent = content {
            image(pageBitmap)
            text(promptText)
        }
        val text = runWithFallback(
            primary = primaryTranslationModel,
            fallback = fallbackTranslationModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    buffer.append(part)
                }
            }
            buffer.toString().trim()
        }
        return text.takeIf { it.isNotEmpty() }
            ?: error("Réponse vide reçue pour la page $pageNumber.")
    }

    suspend fun extractArabicText(
        pageBitmap: Bitmap,
        pageNumber: Int,
        totalPages: Int,
        documentTitle: String,
        sectionHint: String?
    ): String {
        val hintLine = sectionHint?.let { "\nSection probable : $it." } ?: ""
        val inputContent = content {
            image(pageBitmap)
            text(
                """
                Document : $documentTitle
                Page : $pageNumber / $totalPages.$hintLine
                Transcris uniquement le texte arabe complet de cette page pour sa lecture vocale par synthèse audio.
                """.trimIndent()
            )
        }
        return runWithFallback(
            primary = arabicPrimaryModel,
            fallback = arabicFallbackModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    buffer.append(part)
                }
            }
            buffer.toString().trim().ifBlank {
                error("Aucun texte arabe exploitable n’a été détecté sur la page $pageNumber.")
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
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
            Feuillet / Page : $pageNumber sur $totalPages.$hintLine
            Traduis fidèlement cette page en français en parlant directement à la place de l'auteur (sans jamais dire « l'auteur présente » ni « le traité explique ») et en conservant exactement sa mise en forme (titres, sous-titres, vers, tableaux, figures géomantiques debout, listes et notes).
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
