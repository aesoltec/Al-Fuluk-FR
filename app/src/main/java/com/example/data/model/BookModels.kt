package com.example.data.model

data class BookSection(
    val id: String,
    val titleFr: String,
    val arabicTitle: String,
    val startPdfPage: Int,
    val endPdfPage: Int,
    val descriptionFr: String
)

enum class ViewMode {
    SPLIT,
    FRENCH,
    ORIGINAL
}

enum class MainTab {
    READER,
    LIBRARY,
    EXPORT,
    SETTINGS
}

enum class PdfExportStyle {
    CLASSIC_SERIF,
    MODERN_CLEAN
}

enum class ExportScope {
    CURRENT_PAGE,
    CUSTOM_RANGE,
    SELECTED_CHAPTER,
    ALL_TRANSLATED
}

data class ActiveDocument(
    val id: String,
    val title: String,
    val subtitle: String,
    val localFilePath: String,
    val pageCount: Int,
    val isBundledTreatise: Boolean
)

object TreatiseCatalog {
    const val BUNDLED_DOC_ID = "al_fuluk_al_mashhun"
    const val BUNDLED_ASSET_NAME = "al_fuluk_al_mashhun.pdf"
    const val BUNDLED_TITLE = "L’Arche chargée (Al-Fuluk al-Mashḥūn)"
    const val BUNDLED_SUBTITLE = "Traité sur la science préservée de la géomancie — Cheikh Muḥammad al-Baḥrī al-Azdī"

    val sections: List<BookSection> = listOf(
        BookSection(
            id = "cover",
            titleFr = "Couverture, page de titre & biographie",
            arabicTitle = "الغلاف وترجمة المؤلف",
            startPdfPage = 1,
            endPdfPage = 10,
            descriptionFr = "Page de couverture, données d’édition (Oman, 2010) et portrait du cheikh Muḥammad ibn Shammās al-Baḥrī."
        ),
        BookSection(
            id = "forewords",
            titleFr = "Préfaces officielles",
            arabicTitle = "التقديم",
            startPdfPage = 11,
            endPdfPage = 16,
            descriptionFr = "Avant-propos de S.E. Muḥammad ibn Aḥmad Āl Bū Sa‘īdī et présentation de ‘Abdallāh ibn Sulṭān al-Maḥrūqī."
        ),
        BookSection(
            id = "muqaddima",
            titleFr = "Mon introduction (Al-Muqaddima)",
            arabicTitle = "المقدمة",
            startPdfPage = 17,
            endPdfPage = 20,
            descriptionFr = "Pourquoi j’ai composé ce livre, les maîtres dont j’ai recueilli l’héritage et la voie juste de la science du sable."
        ),
        BookSection(
            id = "tamhid",
            titleFr = "Préambule & poème didactique",
            arabicTitle = "التمهيد والأرجوزة",
            startPdfPage = 21,
            endPdfPage = 26,
            descriptionFr = "Fondements historiques et vers didactiques de Cheikh ‘Āmir al-‘Abādī al-Nizwī."
        ),
        BookSection(
            id = "figures_elements",
            titleFr = "Les 16 figures & les 4 éléments",
            arabicTitle = "بيان الأشكال الستة عشر والنهمات",
            startPdfPage = 27,
            endPdfPage = 31,
            descriptionFr = "Présentation des seize figures géomantiques, des éléments (feu, air, eau, terre) et du tracé du Takht."
        ),
        BookSection(
            id = "conditions_taskin",
            titleFr = "Conditions du tirage & tables des Taskīn",
            arabicTitle = "شروط التخت والتساكين",
            startPdfPage = 32,
            endPdfPage = 58,
            descriptionFr = "Règles de validité, dispositions des figures (Ṭabī‘a, Ḥurūf, Abjad, Abdaḥ, Buzdaḥ/Zanātī, Dā’ira, Sukunā, Aḍdād)."
        ),
        BookSection(
            id = "letters_planets",
            titleFr = "Lettres, Ayyqagh & attributions planétaires",
            arabicTitle = "أيقغ والمراتب والكواكب",
            startPdfPage = 59,
            endPdfPage = 85,
            descriptionFr = "Correspondances numériques des lettres, degrés, jours, planètes et natures humorales des figures."
        ),
        BookSection(
            id = "houses_judge",
            titleFr = "Les 16 Maisons & la sentence du Juge",
            arabicTitle = "البيوت الستة عشر والحكم على الجملة",
            startPdfPage = 86,
            endPdfPage = 90,
            descriptionFr = "Significations des seize maisons du thème géomantique, des témoins et de la quinzième maison (le Juge)."
        ),
        BookSection(
            id = "judgments_general",
            titleFr = "Jugements thématiques (Partie I)",
            arabicTitle = "أبواب الأحكام: الصدق والزواج والحمل والدين",
            startPdfPage = 91,
            endPdfPage = 155,
            descriptionFr = "Véracité du thème, mariage, grossesse, dettes, créances, associations, procès et litiges."
        ),
        BookSection(
            id = "judgments_absent_health",
            titleFr = "Absents, maladies, voyages & trésors",
            arabicTitle = "الغائب والمرض والسفر والسرقة والدفين",
            startPdfPage = 156,
            endPdfPage = 212,
            descriptionFr = "Nouvelles des absents, pronostic des maladies, voyages sur terre et mer, objets perdus, vols et trésors enfouis."
        ),
        BookSection(
            id = "damir_zairja",
            titleFr = "Extraction du Ḍamīr & Zā’irja",
            arabicTitle = "إخراج الضمير والزائجة",
            startPdfPage = 213,
            endPdfPage = 303,
            descriptionFr = "Méthodes d’extraction de la pensée cachée (Ḍamīr), noms et procédés combinatoires de la Zā’irja."
        ),
        BookSection(
            id = "misc_rulers_weather",
            titleFr = "Rois, guerres, pluies & questions diverses",
            arabicTitle = "أحكام السلاطين والحروب والأمطار",
            startPdfPage = 304,
            endPdfPage = 318,
            descriptionFr = "Affaires des souverains, issue des conflits, présages météorologiques, récoltes et navigation."
        ),
        BookSection(
            id = "aristotle_sayings",
            titleFr = "Dits attribués à Aristote sur les 16 figures",
            arabicTitle = "قول أرسطو في الأشكال الستة عشر",
            startPdfPage = 319,
            endPdfPage = 356,
            descriptionFr = "Interprétations détaillées de chacune des seize figures selon la tradition attribuée au Sage Aristote."
        ),
        BookSection(
            id = "special_methods",
            titleFr = "Procédés complémentaires & synthèses",
            arabicTitle = "فوائد واستخراجات متفرقة",
            startPdfPage = 357,
            endPdfPage = 369,
            descriptionFr = "Règles synthétiques complémentaires, calculs dérivés et conseils pratiques à l’intention du chercheur."
        ),
        BookSection(
            id = "qura_tables",
            titleFr = "Tables divinatoires Qur‘a (Alif à Ṭā’)",
            arabicTitle = "القرعة الرملية وجداول الحروف",
            startPdfPage = 370,
            endPdfPage = 390,
            descriptionFr = "Tirage par Qur‘a ramliyya et tableaux de réponses versifiées pour les dix lettres (أ jusqu’à ط)."
        ),
        BookSection(
            id = "original_toc",
            titleFr = "Table des matières & colophon",
            arabicTitle = "فهرس الموضوعات",
            startPdfPage = 391,
            endPdfPage = 407,
            descriptionFr = "Index complet des chapitres de mon livre et achevé d’imprimer."
        )
    )

    fun findSectionForPage(pageNumber: Int): BookSection? =
        sections.firstOrNull { pageNumber in it.startPdfPage..it.endPdfPage }

    fun findSectionsByIds(sectionIds: Collection<String>): List<BookSection> {
        val idSet = sectionIds.toSet()
        return sections.filter { it.id in idSet }
    }

    fun resolvePageNumbersForSections(sectionIds: Collection<String>): Set<Int> {
        val selected = findSectionsByIds(sectionIds)
        if (selected.isEmpty()) return emptySet()
        val result = LinkedHashSet<Int>()
        for (sec in selected) {
            for (p in sec.startPdfPage..sec.endPdfPage) {
                result.add(p)
            }
        }
        return result
    }
}
