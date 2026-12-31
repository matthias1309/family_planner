package de.familyplanner.android.feature.meals.domain.recipe

/** Ein Wort passt zur Gruppe, wenn es mit einem Anfang beginnt oder auf ein Ende endet. */
private data class Rule(
    val ingredient: MainIngredient,
    val starts: List<String>,
    val ends: List<String>,
) {
    fun matches(words: List<String>) = words.any { word -> starts.any(word::startsWith) || ends.any(word::endsWith) }
}

/** Die Reihenfolge entscheidet: Die erste passende Gruppe gilt („Reisnudeln“ sind Nudeln). */
private val Rules =
    listOf(
        Rule(MainIngredient.LEGUMES, listOf("kichererbse", "linse", "kidney"), listOf("bohne", "bohnen", "linsen")),
        Rule(
            MainIngredient.PASTA,
            listOf(
                "nudel",
                "spaghetti",
                "penne",
                "fusilli",
                "tagliatelle",
                "lasagne",
                "makkaroni",
                "farfalle",
                "rigatoni",
                "tortellini",
                "ravioli",
                "gnocchi",
                "spätzle",
            ),
            listOf("nudeln", "spaghetti", "pasta"),
        ),
        Rule(
            MainIngredient.FISH,
            listOf("fisch", "lachs", "thunfisch", "garnele", "forelle", "kabeljau", "shrimp"),
            listOf("fisch", "fischfilet", "lachs", "lachsfilet", "garnelen"),
        ),
        Rule(
            MainIngredient.MEAT,
            listOf(
                "hack",
                "fleisch",
                "hähnchen",
                "huhn",
                "hühner",
                "pute",
                "rinder",
                "schweine",
                "schinken",
                "speck",
                "salami",
                "würstchen",
                "bacon",
                "gulasch",
                "chorizo",
            ),
            listOf("fleisch", "hack", "schinken", "speck", "wurst", "würstchen", "schnitzel"),
        ),
        Rule(MainIngredient.RICE, listOf("reis", "risotto"), listOf("reis")),
        Rule(MainIngredient.POTATOES, listOf("kartoffel", "pommes", "süßkartoffel"), listOf("kartoffel", "kartoffeln")),
        Rule(
            MainIngredient.DOUGH,
            listOf("pizzateig", "blätterteig", "hefeteig", "wrap", "tortilla", "brot", "brötchen", "toast", "baguette"),
            listOf("teig", "brot", "brötchen", "tortillas", "wraps"),
        ),
        Rule(
            MainIngredient.VEGETABLES,
            listOf(
                "gemüse",
                "lauch",
                "möhre",
                "karotte",
                "zucchini",
                "brokkoli",
                "blumenkohl",
                "paprika",
                "spinat",
                "aubergine",
                "kürbis",
                "tomate",
                "erbse",
                "kohlrabi",
                "champignon",
                "fenchel",
                "sellerie",
                "gurke",
                "mais",
            ),
            listOf("gemüse", "tomaten", "kohl"),
        ),
    )

/** Wörter mit diesen Enden sagen nichts über das Gericht („Gemüsebrühe“, „Tomatenmark“). */
private val SideWords =
    listOf("brühe", "fond", "essig", "sauce", "soße", "stärke", "gewürz", "mehl", "öl", "paste", "sprossen", "pulver", "mark")

private val VegetableNames = listOf("grüne bohnen", "fleischtomate")

private val NonLetters = Regex("[^a-zäöüß]+")

private fun groupOf(name: String): MainIngredient? {
    val lower = name.lowercase()
    // Sonst gälten sie als Hülsenfrüchte bzw. Fleisch.
    if (VegetableNames.any { it in lower }) return MainIngredient.VEGETABLES
    val words = lower.split(NonLetters).filter { word -> word.isNotEmpty() && SideWords.none(word::endsWith) }
    return Rules.firstOrNull { it.matches(words) }?.ingredient
}

/**
 * Vorschlag aus den Zutatennamen (REQ-MEAL-087), höchstens zwei in Zutatenreihenfolge. Gemüse ist fast überall dabei
 * und zählt nur, wenn sonst nichts passt.
 */
fun suggestMainIngredients(names: List<String>): Set<MainIngredient> {
    val found = names.mapNotNull(::groupOf).distinct()
    val specific = found.filterNot { it == MainIngredient.VEGETABLES }
    return specific.ifEmpty { found }.take(RecipeLimits.MAIN_INGREDIENTS_MAX).toSet()
}
