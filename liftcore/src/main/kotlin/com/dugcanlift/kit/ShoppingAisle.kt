package com.dugcanlift.kit

import java.text.Normalizer

/**
 * The aisle a shopping-list line goes under. Ten fixed aisles, in display order ([entries]), with
 * the approved headings ([title]) and the ids the fixture and the watch snapshot use ([id]).
 *
 * The Kotlin twin of the iOS kit's `ShoppingAisle` and the web's `cook/web/aisles.js`, all three
 * tested against dugcanlift-kit's `data/aisles-cases.json`, written by hand before any matcher and
 * copied here byte for byte with its `.sha256`. [TABLE] is `aisles.js`'s table entry for entry
 * (504 phrases, as of dugcanlift-kit `shopping-aisles` a13cca0): change it in all three or none.
 *
 * - A unit of can, cans, jar, jars, tin or tins is [CANNED], checked first.
 * - Otherwise the name is NFC-normalized, lowercased and split on runs of anything that is not a
 *   letter or a digit. A table phrase matches a contiguous run of those words, an input word
 *   matching a table word when equal, or equal after dropping a trailing "s" or "es".
 * - The match with the most words wins; a tie goes to the one that starts latest (the head noun
 *   of "chicken stock" is "stock"). No match is [OTHER].
 * - "Other is fine, a wrong aisle is not": a word that could mean two aisles ("beans", "tuna",
 *   "peppers") stays out of the table.
 *
 * Derived, never stored: no aisle reaches a store, a backup or a plan link, so the table can
 * improve without a migration. Each Android app stamps it on its own shopping lines.
 */
enum class ShoppingAisle(val id: String, val title: String) {
    PRODUCE("produce", "Produce"),
    MEAT("meat", "Meat & seafood"),
    DAIRY("dairy", "Dairy & eggs"),
    BAKERY("bakery", "Bakery"),
    FROZEN("frozen", "Frozen"),
    CANNED("canned", "Canned & jarred"),
    PANTRY("pantry", "Pantry"),
    SPICES("spices", "Spices"),
    DRINKS("drinks", "Drinks"),
    OTHER("other", "Other");

    /** What an added line's text reads as: [item] and, when the parse found one, [unit]. */
    data class AddedItem(val item: String, val unit: String?)

    companion object {
        /** Parsed units that make a line canned, whatever its name. */
        val CANNED_UNITS = listOf("can", "cans", "jar", "jars", "tin", "tins")

        fun fromId(id: String): ShoppingAisle? = entries.firstOrNull { it.id == id }

        /** Whether a parsed unit is a can, jar or tin. */
        fun isCannedUnit(unit: String?): Boolean = unit != null && unit.lowercase() in CANNED_UNITS

        /** The aisle for a parsed item name and, when there is one, its parsed unit. */
        fun of(name: String, unit: String? = null): ShoppingAisle {
            if (isCannedUnit(unit)) return CANNED
            val input = words(name)
            var best: ShoppingAisle? = null
            var bestLength = 0
            var bestStart = -1
            for ((phrase, aisle) in PHRASES) {
                val n = phrase.size
                if (n < bestLength || n > input.size) continue
                var start = input.size - n
                while (start >= 0) {
                    if (n == bestLength && start <= bestStart) break
                    if ((0 until n).all { wordMatches(input[start + it], phrase[it]) }) {
                        best = aisle
                        bestLength = n
                        bestStart = start
                        break
                    }
                    start--
                }
            }
            return best ?: OTHER
        }

        /**
         * The aisle of a derived line: [OTHER] unless some ingredient behind it had a parsed item;
         * [CANNED] when any had a can or jar unit; otherwise the line's [key] through [of].
         */
        fun forKey(key: String, ingredients: List<RecipeIngredient>): ShoppingAisle {
            val parsed = ingredients.filter { it.item != null }
            if (parsed.isEmpty()) return OTHER
            if (parsed.any { isCannedUnit(it.unit) }) return CANNED
            return of(key)
        }

        /**
         * What an added line's text reads as, or null. First [IngredientParser] on the whole text
         * ("2 lemons"); then the shape Add ingredients writes, "Name, amounts" ("Chicken thigh,
         * 600 g"): the text before the first comma, trimmed of spaces, when the parser reads a
         * quantity from the rest put in front of it ("600 g Chicken thigh"); the unit is the one
         * that parse finds. Without the second step every line Add ingredients writes would be
         * Other, because the parser reads a quantity only at the start of a line.
         */
        fun addedItem(text: String): AddedItem? {
            val whole = IngredientParser.parse(text)
            whole.item?.let { return AddedItem(it, whole.unit) }
            val comma = text.indexOf(',')
            if (comma < 0) return null
            val name = text.substring(0, comma).trim(' ')
            if (name.isEmpty()) return null
            val turned = IngredientParser.parse(text.substring(comma + 1) + " " + name)
            if (turned.item == null || turned.qty == null) return null
            return AddedItem(name, turned.unit)
        }

        /** The aisle of an added line's text; [OTHER] when it reads as nothing. */
        fun ofAddedText(text: String): ShoppingAisle {
            val read = addedItem(text) ?: return OTHER
            return of(read.item, read.unit)
        }

        /**
         * Items under their aisles, in display order, each aisle keeping its items in their
         * incoming order. An aisle with nothing in it is left out.
         */
        fun <T> grouped(items: List<T>, aisleOf: (T) -> ShoppingAisle): List<Pair<ShoppingAisle, List<T>>> {
            val buckets = items.groupBy(aisleOf)
            return entries.mapNotNull { aisle -> buckets[aisle]?.takeIf { it.isNotEmpty() }?.let { aisle to it } }
        }

        /** NFC, lowercased, split on anything not a letter (L*) or digit (N*), by code point. */
        internal fun words(name: String): List<String> {
            val text = Normalizer.normalize(name, Normalizer.Form.NFC).lowercase()
            val out = ArrayList<String>()
            val current = StringBuilder()
            var i = 0
            while (i < text.length) {
                val cp = text.codePointAt(i)
                if (isWordCodePoint(cp)) {
                    current.appendCodePoint(cp)
                } else if (current.isNotEmpty()) {
                    out += current.toString()
                    current.setLength(0)
                }
                i += Character.charCount(cp)
            }
            if (current.isNotEmpty()) out += current.toString()
            return out
        }

        private fun isWordCodePoint(cp: Int): Boolean = when (Character.getType(cp).toByte()) {
            Character.UPPERCASE_LETTER, Character.LOWERCASE_LETTER, Character.TITLECASE_LETTER,
            Character.MODIFIER_LETTER, Character.OTHER_LETTER,
            Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
            else -> false
        }

        /** Equal, or equal less a trailing "s" or "es", compared as code units. */
        private fun wordMatches(input: String, word: String): Boolean =
            input == word ||
                (input.length == word.length + 1 && input.endsWith("s") && input.startsWith(word)) ||
                (input.length == word.length + 2 && input.endsWith("es") && input.startsWith(word))

        private val PHRASES: List<Pair<List<String>, ShoppingAisle>> by lazy {
            TABLE.map { (phrase, aisle) -> phrase.split(' ') to aisle }
        }

        /**
         * One phrase an entry: words in their base form, lowercase, NFC, one space between. A
         * phrase only an irregular plural reaches ("berries") is written out. `cook/web/aisles.js`'s
         * table, entry for entry.
         */
        val TABLE: Map<String, ShoppingAisle> = mapOf(
        // TABLE BEGIN
        // Produce
        "apple" to PRODUCE,
        "apricot" to PRODUCE,
        "artichoke" to PRODUCE,
        "arugula" to PRODUCE,
        "asparagus" to PRODUCE,
        "aubergine" to PRODUCE,
        "avocado" to PRODUCE,
        "banana" to PRODUCE,
        "basil" to PRODUCE,
        "bean sprout" to PRODUCE,
        "beet" to PRODUCE,
        "beetroot" to PRODUCE,
        "bell pepper" to PRODUCE,
        "berries" to PRODUCE,
        "berry" to PRODUCE,
        "blackberries" to PRODUCE,
        "blackberry" to PRODUCE,
        "blueberries" to PRODUCE,
        "blueberry" to PRODUCE,
        "bok choy" to PRODUCE,
        "broccoli" to PRODUCE,
        "broccolini" to PRODUCE,
        "cabbage" to PRODUCE,
        "cantaloupe" to PRODUCE,
        "capsicum" to PRODUCE,
        "carrot" to PRODUCE,
        "cauliflower" to PRODUCE,
        "cauliflower rice" to PRODUCE,
        "celery" to PRODUCE,
        "chard" to PRODUCE,
        "cherries" to PRODUCE,
        "cherry" to PRODUCE,
        "chile" to PRODUCE,
        "chili" to PRODUCE,
        "chilli" to PRODUCE,
        "chive" to PRODUCE,
        "chives" to PRODUCE,
        "cilantro" to PRODUCE,
        "collard" to PRODUCE,
        "corn" to PRODUCE,
        "courgette" to PRODUCE,
        "cranberries" to PRODUCE,
        "cranberry" to PRODUCE,
        "cucumber" to PRODUCE,
        "dill" to PRODUCE,
        "eggplant" to PRODUCE,
        "endive" to PRODUCE,
        "fennel" to PRODUCE,
        "fig" to PRODUCE,
        "fresh herb" to PRODUCE,
        "fresh oregano" to PRODUCE,
        "fresh rosemary" to PRODUCE,
        "fresh sage" to PRODUCE,
        "fresh thyme" to PRODUCE,
        "fruit" to PRODUCE,
        "garlic" to PRODUCE,
        "garlic clove" to PRODUCE,
        "ginger" to PRODUCE,
        "grape" to PRODUCE,
        "grapefruit" to PRODUCE,
        "green bean" to PRODUCE,
        "green pepper" to PRODUCE,
        "habanero" to PRODUCE,
        "jalapeno" to PRODUCE,
        "jalapeño" to PRODUCE,
        "kale" to PRODUCE,
        "kiwi" to PRODUCE,
        "leek" to PRODUCE,
        "lemon" to PRODUCE,
        "lemon juice" to PRODUCE,
        "lemongrass" to PRODUCE,
        "lettuce" to PRODUCE,
        "lime" to PRODUCE,
        "lime juice" to PRODUCE,
        "mango" to PRODUCE,
        "melon" to PRODUCE,
        "mint" to PRODUCE,
        "mushroom" to PRODUCE,
        "mustard green" to PRODUCE,
        "nectarine" to PRODUCE,
        "okra" to PRODUCE,
        "onion" to PRODUCE,
        "orange" to PRODUCE,
        "papaya" to PRODUCE,
        "parsley" to PRODUCE,
        "parsnip" to PRODUCE,
        "pea" to PRODUCE,
        "peach" to PRODUCE,
        "pear" to PRODUCE,
        "pineapple" to PRODUCE,
        "plantain" to PRODUCE,
        "plum" to PRODUCE,
        "poblano" to PRODUCE,
        "pomegranate" to PRODUCE,
        "potato" to PRODUCE,
        "pumpkin" to PRODUCE,
        "radish" to PRODUCE,
        "raspberries" to PRODUCE,
        "raspberry" to PRODUCE,
        "red pepper" to PRODUCE,
        "romaine" to PRODUCE,
        "salad" to PRODUCE,
        "scallion" to PRODUCE,
        "serrano" to PRODUCE,
        "shallot" to PRODUCE,
        "snap pea" to PRODUCE,
        "snow pea" to PRODUCE,
        "spinach" to PRODUCE,
        "sprout" to PRODUCE,
        "squash" to PRODUCE,
        "strawberries" to PRODUCE,
        "strawberry" to PRODUCE,
        "tomato" to PRODUCE,
        "turnip" to PRODUCE,
        "vegetable" to PRODUCE,
        "watercress" to PRODUCE,
        "watermelon" to PRODUCE,
        "yam" to PRODUCE,
        "yellow pepper" to PRODUCE,
        "zucchini" to PRODUCE,
        // Meat & seafood
        "bacon" to MEAT,
        "beef" to MEAT,
        "bratwurst" to MEAT,
        "brisket" to MEAT,
        "calamari" to MEAT,
        "chicken" to MEAT,
        "chorizo" to MEAT,
        "clam" to MEAT,
        "cod" to MEAT,
        "crab" to MEAT,
        "duck" to MEAT,
        "fish" to MEAT,
        "haddock" to MEAT,
        "halibut" to MEAT,
        "ham" to MEAT,
        "kielbasa" to MEAT,
        "lamb" to MEAT,
        "lobster" to MEAT,
        "meatball" to MEAT,
        "mince" to MEAT,
        "mussel" to MEAT,
        "mutton" to MEAT,
        "octopus" to MEAT,
        "oyster" to MEAT,
        "pancetta" to MEAT,
        "pepperoni" to MEAT,
        "pork" to MEAT,
        "prawn" to MEAT,
        "prosciutto" to MEAT,
        "salami" to MEAT,
        "salmon" to MEAT,
        "sausage" to MEAT,
        "scallop" to MEAT,
        "shrimp" to MEAT,
        "sirloin" to MEAT,
        "snapper" to MEAT,
        "squid" to MEAT,
        "steak" to MEAT,
        "swordfish" to MEAT,
        "tilapia" to MEAT,
        "trout" to MEAT,
        "tuna steak" to MEAT,
        "turkey" to MEAT,
        "veal" to MEAT,
        "venison" to MEAT,
        // Dairy & eggs
        "brie" to DAIRY,
        "butter" to DAIRY,
        "buttermilk" to DAIRY,
        "cheddar" to DAIRY,
        "cheese" to DAIRY,
        "cream" to DAIRY,
        "creamer" to DAIRY,
        "creme fraiche" to DAIRY,
        "crème fraîche" to DAIRY,
        "egg" to DAIRY,
        "feta" to DAIRY,
        "gouda" to DAIRY,
        "gruyere" to DAIRY,
        "gruyère" to DAIRY,
        "half and half" to DAIRY,
        "halloumi" to DAIRY,
        "kefir" to DAIRY,
        "margarine" to DAIRY,
        "mascarpone" to DAIRY,
        "milk" to DAIRY,
        "mozzarella" to DAIRY,
        "parmesan" to DAIRY,
        "parmigiano" to DAIRY,
        "pecorino" to DAIRY,
        "provolone" to DAIRY,
        "ricotta" to DAIRY,
        "yoghurt" to DAIRY,
        "yogurt" to DAIRY,
        // Bakery
        "bagel" to BAKERY,
        "baguette" to BAKERY,
        "bread" to BAKERY,
        "bread roll" to BAKERY,
        "brioche" to BAKERY,
        "bun" to BAKERY,
        "ciabatta" to BAKERY,
        "croissant" to BAKERY,
        "dinner roll" to BAKERY,
        "flatbread" to BAKERY,
        "focaccia" to BAKERY,
        "muffin" to BAKERY,
        "naan" to BAKERY,
        "pita" to BAKERY,
        "sourdough" to BAKERY,
        "tortilla" to BAKERY,
        // Frozen
        "edamame" to FROZEN,
        "filo" to FROZEN,
        "frozen" to FROZEN,
        "frozen berries" to FROZEN,
        "frozen berry" to FROZEN,
        "frozen blueberries" to FROZEN,
        "frozen blueberry" to FROZEN,
        "frozen broccoli" to FROZEN,
        "frozen cauliflower rice" to FROZEN,
        "frozen chicken" to FROZEN,
        "frozen corn" to FROZEN,
        "frozen fish" to FROZEN,
        "frozen fruit" to FROZEN,
        "frozen mango" to FROZEN,
        "frozen mixed vegetable" to FROZEN,
        "frozen pea" to FROZEN,
        "frozen raspberries" to FROZEN,
        "frozen shrimp" to FROZEN,
        "frozen spinach" to FROZEN,
        "frozen strawberries" to FROZEN,
        "frozen strawberry" to FROZEN,
        "frozen vegetable" to FROZEN,
        "frozen yogurt" to FROZEN,
        "gelato" to FROZEN,
        "ice" to FROZEN,
        "ice cream" to FROZEN,
        "phyllo" to FROZEN,
        "popsicle" to FROZEN,
        "puff pastry" to FROZEN,
        "sorbet" to FROZEN,
        // Canned & jarred
        "adobo" to CANNED,
        "anchovies" to CANNED,
        "anchovy" to CANNED,
        "apple sauce" to CANNED,
        "applesauce" to CANNED,
        "artichoke heart" to CANNED,
        "baked bean" to CANNED,
        "bamboo shoot" to CANNED,
        "black bean" to CANNED,
        "broth" to CANNED,
        "butter bean" to CANNED,
        "can diced tomato" to CANNED,
        "can tomato" to CANNED,
        "canned" to CANNED,
        "canned chicken" to CANNED,
        "canned corn" to CANNED,
        "canned diced tomato" to CANNED,
        "canned fruit" to CANNED,
        "canned green bean" to CANNED,
        "canned mushroom" to CANNED,
        "canned pea" to CANNED,
        "canned peach" to CANNED,
        "canned pear" to CANNED,
        "canned pineapple" to CANNED,
        "canned pumpkin" to CANNED,
        "canned salmon" to CANNED,
        "canned tomato" to CANNED,
        "cannellini bean" to CANNED,
        "caper" to CANNED,
        "chickpea" to CANNED,
        "chili bean" to CANNED,
        "coconut cream" to CANNED,
        "coconut milk" to CANNED,
        "condensed milk" to CANNED,
        "cranberry sauce" to CANNED,
        "crushed tomato" to CANNED,
        "evaporated milk" to CANNED,
        "fire roasted tomato" to CANNED,
        "garbanzo bean" to CANNED,
        "jarred" to CANNED,
        "kidney bean" to CANNED,
        "marinara" to CANNED,
        "marinara sauce" to CANNED,
        "navy bean" to CANNED,
        "olive" to CANNED,
        "passata" to CANNED,
        "pasta sauce" to CANNED,
        "pickle" to CANNED,
        "pinto bean" to CANNED,
        "pumpkin puree" to CANNED,
        "refried bean" to CANNED,
        "roasted red pepper" to CANNED,
        "salsa" to CANNED,
        "sardine" to CANNED,
        "sauerkraut" to CANNED,
        "soup" to CANNED,
        "stock" to CANNED,
        "sun dried tomato" to CANNED,
        "tinned" to CANNED,
        "tinned tomato" to CANNED,
        "tomato paste" to CANNED,
        "tomato puree" to CANNED,
        "tomato sauce" to CANNED,
        "water chestnut" to CANNED,
        "white bean" to CANNED,
        // Pantry
        "agave" to PANTRY,
        "almond" to PANTRY,
        "almond butter" to PANTRY,
        "apple butter" to PANTRY,
        "baking powder" to PANTRY,
        "baking soda" to PANTRY,
        "barley" to PANTRY,
        "bouillon" to PANTRY,
        "bread crumb" to PANTRY,
        "breadcrumb" to PANTRY,
        "bulgur" to PANTRY,
        "cashew" to PANTRY,
        "cashew butter" to PANTRY,
        "cereal" to PANTRY,
        "chip" to PANTRY,
        "chocolate" to PANTRY,
        "cocoa" to PANTRY,
        "cocoa butter" to PANTRY,
        "coconut flake" to PANTRY,
        "cookie" to PANTRY,
        "cooking spray" to PANTRY,
        "cooking wine" to PANTRY,
        "corn flake" to PANTRY,
        "corn starch" to PANTRY,
        "cornflakes" to PANTRY,
        "cornmeal" to PANTRY,
        "cornstarch" to PANTRY,
        "couscous" to PANTRY,
        "cracker" to PANTRY,
        "cream of tartar" to PANTRY,
        "curry paste" to PANTRY,
        "desiccated coconut" to PANTRY,
        "dressing" to PANTRY,
        "dried" to PANTRY,
        "dried apricot" to PANTRY,
        "dried bean" to PANTRY,
        "dried cherries" to PANTRY,
        "dried cranberries" to PANTRY,
        "dried cranberry" to PANTRY,
        "dried fruit" to PANTRY,
        "dried mango" to PANTRY,
        "dried mushroom" to PANTRY,
        "dry bean" to PANTRY,
        "farro" to PANTRY,
        "fettuccine" to PANTRY,
        "flaxseed" to PANTRY,
        "flour" to PANTRY,
        "fusilli" to PANTRY,
        "gelatin" to PANTRY,
        "granola" to PANTRY,
        "grits" to PANTRY,
        "hazelnut" to PANTRY,
        "hoisin" to PANTRY,
        "honey" to PANTRY,
        "jam" to PANTRY,
        "jelly" to PANTRY,
        "jerky" to PANTRY,
        "ketchup" to PANTRY,
        "lentil" to PANTRY,
        "linguine" to PANTRY,
        "macadamia" to PANTRY,
        "macaroni" to PANTRY,
        "marshmallow" to PANTRY,
        "mayo" to PANTRY,
        "mayonnaise" to PANTRY,
        "milk powder" to PANTRY,
        "mirin" to PANTRY,
        "molasses" to PANTRY,
        "mustard" to PANTRY,
        "noodle" to PANTRY,
        "nut" to PANTRY,
        "nut butter" to PANTRY,
        "oat" to PANTRY,
        "oatmeal" to PANTRY,
        "oil" to PANTRY,
        "olive oil" to PANTRY,
        "orzo" to PANTRY,
        "panko" to PANTRY,
        "pasta" to PANTRY,
        "peanut" to PANTRY,
        "peanut butter" to PANTRY,
        "pecan" to PANTRY,
        "pectin" to PANTRY,
        "penne" to PANTRY,
        "pistachio" to PANTRY,
        "polenta" to PANTRY,
        "popcorn" to PANTRY,
        "powdered milk" to PANTRY,
        "pretzel" to PANTRY,
        "protein powder" to PANTRY,
        "prune" to PANTRY,
        "quinoa" to PANTRY,
        "raisin" to PANTRY,
        "ramen" to PANTRY,
        "rice" to PANTRY,
        "rice wine" to PANTRY,
        "rigatoni" to PANTRY,
        "sauce" to PANTRY,
        "seed" to PANTRY,
        "sesame" to PANTRY,
        "shortening" to PANTRY,
        "shredded coconut" to PANTRY,
        "soba" to PANTRY,
        "spaghetti" to PANTRY,
        "split pea" to PANTRY,
        "sriracha" to PANTRY,
        "starch" to PANTRY,
        "stevia" to PANTRY,
        "stock cube" to PANTRY,
        "sugar" to PANTRY,
        "syrup" to PANTRY,
        "tahini" to PANTRY,
        "tamari" to PANTRY,
        "udon" to PANTRY,
        "vanilla" to PANTRY,
        "vinegar" to PANTRY,
        "walnut" to PANTRY,
        "worcestershire" to PANTRY,
        "yeast" to PANTRY,
        // Spices
        "allspice" to SPICES,
        "anise" to SPICES,
        "bay leaf" to SPICES,
        "bay leaves" to SPICES,
        "black pepper" to SPICES,
        "caraway seed" to SPICES,
        "cardamom" to SPICES,
        "cayenne" to SPICES,
        "celery seed" to SPICES,
        "chile powder" to SPICES,
        "chili flake" to SPICES,
        "chili powder" to SPICES,
        "chipotle powder" to SPICES,
        "cinnamon" to SPICES,
        "clove" to SPICES,
        "coriander seed" to SPICES,
        "crushed red pepper" to SPICES,
        "cumin" to SPICES,
        "cumin seed" to SPICES,
        "curry powder" to SPICES,
        "dried basil" to SPICES,
        "dried chile" to SPICES,
        "dried chili" to SPICES,
        "dried dill" to SPICES,
        "dried herb" to SPICES,
        "dried mint" to SPICES,
        "dried parsley" to SPICES,
        "dry mustard" to SPICES,
        "fennel seed" to SPICES,
        "garam masala" to SPICES,
        "garlic powder" to SPICES,
        "ground coriander" to SPICES,
        "ground ginger" to SPICES,
        "herbes de provence" to SPICES,
        "lemon pepper" to SPICES,
        "mustard powder" to SPICES,
        "mustard seed" to SPICES,
        "nutmeg" to SPICES,
        "onion powder" to SPICES,
        "oregano" to SPICES,
        "paprika" to SPICES,
        "pepper flake" to SPICES,
        "peppercorn" to SPICES,
        "red pepper flake" to SPICES,
        "rosemary" to SPICES,
        "saffron" to SPICES,
        "sage" to SPICES,
        "salt" to SPICES,
        "seasoning" to SPICES,
        "spice" to SPICES,
        "sumac" to SPICES,
        "thyme" to SPICES,
        "turmeric" to SPICES,
        "white pepper" to SPICES,
        "za atar" to SPICES,
        // Drinks
        "beer" to DRINKS,
        "bourbon" to DRINKS,
        "cider" to DRINKS,
        "coconut water" to DRINKS,
        "coffee" to DRINKS,
        "drink" to DRINKS,
        "espresso" to DRINKS,
        "gin" to DRINKS,
        "ginger ale" to DRINKS,
        "hot chocolate" to DRINKS,
        "juice" to DRINKS,
        "kombucha" to DRINKS,
        "lemonade" to DRINKS,
        "mineral water" to DRINKS,
        "rum" to DRINKS,
        "seltzer" to DRINKS,
        "soda" to DRINKS,
        "sparkling water" to DRINKS,
        "tea" to DRINKS,
        "tequila" to DRINKS,
        "tonic water" to DRINKS,
        "vermouth" to DRINKS,
        "vodka" to DRINKS,
        "whiskey" to DRINKS,
        "whisky" to DRINKS,
        "wine" to DRINKS,
        // TABLE END
        )
    }
}
