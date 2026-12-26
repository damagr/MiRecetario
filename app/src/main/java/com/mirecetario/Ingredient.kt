package com.mirecetario

data class Ingredient(val quantity: String, val name: String)

private const val NUMBER =
    """(?:\d+\s+\d+/\d+|\d+\s*/\s*\d+|\d+(?:[.,]\d+)?(?:\s*[½¼¾⅓⅔⅛])?|[½¼¾⅓⅔⅛]|""" +
        """(?:una?|unos|unas|medi[oa]|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez)(?=\s))"""

private const val UNIT =
    """(?:kg|kilos?|gramos?|grs?|g|mg|litros?|ml|cl|dl|l|""" +
        """cucharad(?:it)?as?(?:\s+soperas?|\s+de\s+postre|\s+de\s+caf[eé])?|cdas?|cdtas?|cditas?|""" +
        """tazas?|tacitas?|vasos?|vasitos?|dientes?|hojas?|ramas?|ramit[ao]s?|pizcas?|puñados?|latas?|botes?|""" +
        """paquetes?|sobres?|lonchas?|rebanadas?|rodajas?|trozos?|unidad(?:es)?|uds?|manojos?|""" +
        """chorros?|chorritos?|poco|cups?|tbsp|tsp|oz|lb)(?=[\s.,;)]|$)\.?"""

private const val QUANTITY = """$NUMBER(?:\s*(?:-|–|\sa\s|\so\s)\s*$NUMBER)?(?:\s*$UNIT)?"""

// "200 g de harina"
private val QUANTITY_FIRST =
    Regex("""^($QUANTITY)\s*(?:del?\s+)?(\S.*)$""", RegexOption.IGNORE_CASE)

// "Lentejas, 550 g." / "Patatas: 2 medianas" / "Harina (200 g)"
private val QUANTITY_LAST =
    Regex("""^([^:,(\d]+?)\s*[:,(]\s*($QUANTITY)[).]*\s*(.*)$""", RegexOption.IGNORE_CASE)

private val TO_TASTE =
    Regex("""^(.+?)[\s,(]+(al gusto|a gusto|c/n|cantidad necesaria)\)?\.?$""", RegexOption.IGNORE_CASE)

/** Separa la cantidad del nombre. Si no reconoce el formato, deja el texto entero como nombre. */
fun parseIngredient(line: String): Ingredient {
    val text = line.trim()
    QUANTITY_FIRST.find(text)?.destructured?.let { (quantity, name) ->
        return Ingredient(quantity.trim(), name)
    }
    QUANTITY_LAST.find(text)?.destructured?.let { (name, quantity, note) ->
        val cleanNote = note.trim(' ', '.', ')')
        return Ingredient(quantity.trim(' ', '.'), if (cleanNote.isEmpty()) name else "$name ($cleanNote)")
    }
    TO_TASTE.find(text)?.destructured?.let { (name, quantity) ->
        return Ingredient(quantity, name)
    }
    return Ingredient("", text)
}
