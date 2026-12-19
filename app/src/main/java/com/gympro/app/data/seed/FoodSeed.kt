package com.gympro.app.data.seed

import com.gympro.app.data.local.entity.FoodItemEntity

/**
 * Built-in offline food database (English + Urdu names, mostly Pakistani staples).
 *
 * IMPORTANT: every value is a rounded APPROXIMATION per 100 [baseUnit] based on commonly published food-composition
 * figures. Real values vary with recipe, oil, portion and brand. They are NOT laboratory-verified, and the app
 * marks them as estimates ([FoodSource.ESTIMATE]).
 *
 * Nutrition is per 100 g (or per 100 ml when [baseUnit] is "ML"). One [servingUnit] equals [unitBaseAmount] base
 * units (e.g. 1 PIECE of roti = 40 g); [servingSize] is the default quantity offered in that unit.
 * Fibre 0 means "none / negligible", which is stored as 0 rather than unknown.
 */
data class SeedFood(
    val slug: String,
    val name: String,
    val nameUr: String,
    val category: String,
    val kcal: Float,
    val protein: Float,
    val carbs: Float,
    val fat: Float,
    val fiber: Float,
    val baseUnit: String,
    val servingUnit: String,
    val servingSize: Float,
    val unitBaseAmount: Float
)

val FOOD_SEED: List<SeedFood> = listOf(
    SeedFood("roti", "Roti (wheat)", "روٹی", "GRAINS", 300f, 10f, 52f, 5f, 4.5f, "G", "PIECE", 1f, 40f),
    SeedFood("chapati", "Chapati", "چپاتی", "GRAINS", 270f, 9f, 50f, 3f, 4.5f, "G", "PIECE", 1f, 30f),
    SeedFood("paratha", "Paratha (plain)", "پراٹھا", "GRAINS", 325f, 7f, 45f, 13f, 3f, "G", "PIECE", 1f, 80f),
    SeedFood("naan", "Naan", "نان", "GRAINS", 285f, 9f, 50f, 5f, 2f, "G", "PIECE", 1f, 90f),
    SeedFood("bread-white", "Bread (white slice)", "ڈبل روٹی", "GRAINS", 265f, 9f, 49f, 3.2f, 2.7f, "G", "SLICE", 2f, 28f),
    SeedFood("oats", "Oats (dry)", "جئی", "GRAINS", 389f, 16.9f, 66f, 6.9f, 10.6f, "G", "G", 40f, 1f),
    SeedFood("rice-cooked", "Rice (cooked white)", "چاول (پکے ہوئے)", "GRAINS", 130f, 2.7f, 28f, 0.3f, 0.4f, "G", "CUP", 1f, 160f),
    SeedFood("rice-brown", "Brown rice (cooked)", "بھورے چاول (پکے ہوئے)", "GRAINS", 112f, 2.3f, 23.5f, 0.8f, 1.8f, "G", "CUP", 1f, 160f),
    SeedFood("potato-boiled", "Potato (boiled)", "آلو (ابلا ہوا)", "VEGETABLES", 87f, 1.9f, 20f, 0.1f, 1.8f, "G", "PIECE", 1f, 150f),
    SeedFood("sweet-potato", "Sweet potato (boiled)", "شکرقندی (ابلی ہوئی)", "VEGETABLES", 86f, 1.6f, 20f, 0.1f, 3f, "G", "PIECE", 1f, 130f),
    SeedFood("chicken-biryani", "Chicken Biryani", "چکن بریانی", "DISHES", 175f, 8f, 22f, 6f, 1f, "G", "PLATE", 1f, 300f),
    SeedFood("chicken-pulao", "Chicken Pulao", "چکن پلاؤ", "DISHES", 162f, 7f, 21f, 5.5f, 1f, "G", "PLATE", 1f, 300f),
    SeedFood("chicken-karahi", "Chicken Karahi", "چکن کڑاہی", "DISHES", 153f, 14f, 4f, 9f, 1f, "G", "BOWL", 1f, 250f),
    SeedFood("chicken-curry", "Chicken Curry", "چکن سالن", "DISHES", 132f, 11f, 4f, 8f, 1f, "G", "BOWL", 1f, 250f),
    SeedFood("beef-curry", "Beef Curry", "بیف سالن", "DISHES", 162f, 14f, 4f, 10f, 1f, "G", "BOWL", 1f, 250f),
    SeedFood("daal", "Daal (cooked, with tarka)", "دال", "DISHES", 114f, 6.5f, 14f, 3.5f, 3.5f, "G", "BOWL", 1f, 250f),
    SeedFood("chana-masala", "Chana Masala (curry)", "چنا مسالہ", "DISHES", 141f, 6f, 18f, 5f, 5f, "G", "BOWL", 1f, 250f),
    SeedFood("vegetable-curry", "Vegetable Curry", "سبزی کا سالن", "DISHES", 85f, 2f, 9f, 4.5f, 2.5f, "G", "BOWL", 1f, 250f),
    SeedFood("mixed-vegetables", "Mixed Vegetables (steamed)", "مکس سبزیاں", "VEGETABLES", 45f, 2.5f, 9f, 0.4f, 3.5f, "G", "CUP", 1f, 150f),
    SeedFood("salad", "Salad (cucumber, tomato, onion)", "سلاد", "VEGETABLES", 21f, 0.9f, 4f, 0.2f, 1.2f, "G", "BOWL", 1f, 100f),
    SeedFood("egg-boiled", "Boiled Egg", "ابلا ہوا انڈا", "PROTEIN", 155f, 13f, 1.1f, 11f, 0f, "G", "PIECE", 1f, 50f),
    SeedFood("egg-fried", "Fried Egg", "تلا ہوا انڈا", "PROTEIN", 192f, 13.6f, 0.8f, 15f, 0f, "G", "PIECE", 1f, 46f),
    SeedFood("omelette", "Omelette (1 egg)", "آملیٹ", "PROTEIN", 171f, 11f, 1.5f, 13.5f, 0f, "G", "PIECE", 1f, 60f),
    SeedFood("chicken-breast", "Chicken breast (cooked)", "چکن بریسٹ (پکا ہوا)", "PROTEIN", 160f, 31f, 0f, 3.6f, 0f, "G", "PIECE", 1f, 120f),
    SeedFood("chicken-grilled", "Grilled Chicken", "گرل چکن", "PROTEIN", 165f, 29f, 1f, 5f, 0f, "G", "PIECE", 1f, 150f),
    SeedFood("chicken-tikka", "Chicken Tikka", "چکن تکہ", "PROTEIN", 153f, 25f, 2f, 5f, 0.3f, "G", "PIECE", 3f, 60f),
    SeedFood("seekh-kabab", "Seekh Kabab", "سیخ کباب", "PROTEIN", 233f, 17f, 3f, 17f, 0.5f, "G", "PIECE", 2f, 50f),
    SeedFood("beef-cooked", "Beef (cooked)", "بیف (پکا ہوا)", "PROTEIN", 245f, 26f, 0f, 15f, 0f, "G", "G", 100f, 1f),
    SeedFood("fish-cooked", "Fish (cooked)", "مچھلی (پکی ہوئی)", "PROTEIN", 138f, 22f, 0f, 5.5f, 0f, "G", "G", 150f, 1f),
    SeedFood("paneer", "Paneer", "پنیر", "PROTEIN", 266f, 18f, 1.2f, 21f, 0f, "G", "G", 50f, 1f),
    SeedFood("whey-protein", "Whey protein powder", "وہے پروٹین پاؤڈر", "PROTEIN", 400f, 80f, 8f, 6f, 0f, "G", "SCOOP", 1f, 30f),
    SeedFood("chana-boiled", "Chana (boiled chickpeas)", "چنے (ابلے ہوئے)", "LEGUMES", 164f, 8.9f, 27.4f, 2.6f, 7.6f, "G", "CUP", 1f, 160f),
    SeedFood("beans-boiled", "Beans (kidney, boiled)", "راجما (ابلا ہوا)", "LEGUMES", 127f, 8.7f, 22.8f, 0.5f, 6.4f, "G", "CUP", 1f, 180f),
    SeedFood("lentils-boiled", "Lentils (boiled)", "دالیں (ابلی ہوئی)", "LEGUMES", 116f, 9f, 20.1f, 0.4f, 7.9f, "G", "CUP", 1f, 200f),
    SeedFood("chana-roasted", "Roasted chana", "بھنے ہوئے چنے", "SNACKS", 364f, 19f, 61f, 6f, 17f, "G", "HANDFUL", 1f, 30f),
    SeedFood("milk", "Milk (whole)", "دودھ", "DAIRY", 61f, 3.2f, 4.8f, 3.3f, 0f, "ML", "GLASS", 1f, 240f),
    SeedFood("yogurt", "Yogurt (plain)", "دہی", "DAIRY", 62f, 3.5f, 4.7f, 3.3f, 0f, "G", "BOWL", 1f, 150f),
    SeedFood("lassi-sweet", "Lassi (sweet)", "میٹھی لسی", "BEVERAGES", 76f, 2.5f, 12f, 2f, 0f, "ML", "GLASS", 1f, 250f),
    SeedFood("chai-milk", "Chai (milk tea with sugar)", "دودھ والی چائے", "BEVERAGES", 44f, 1.2f, 6.5f, 1.5f, 0f, "ML", "CUP", 1f, 200f),
    SeedFood("banana", "Banana", "کیلا", "FRUITS", 89f, 1.1f, 22.8f, 0.3f, 2.6f, "G", "PIECE", 1f, 118f),
    SeedFood("dates", "Dates", "کھجور", "FRUITS", 282f, 2.5f, 75f, 0.4f, 8f, "G", "PIECE", 3f, 24f),
    SeedFood("apple", "Apple", "سیب", "FRUITS", 52f, 0.3f, 13.8f, 0.2f, 2.4f, "G", "PIECE", 1f, 182f),
    SeedFood("orange", "Orange", "مالٹا", "FRUITS", 47f, 0.9f, 11.8f, 0.1f, 2.4f, "G", "PIECE", 1f, 130f),
    SeedFood("mango", "Mango", "آم", "FRUITS", 60f, 0.8f, 15f, 0.4f, 1.6f, "G", "PIECE", 1f, 200f),
    SeedFood("almonds", "Almonds", "بادام", "NUTS", 579f, 21.2f, 21.6f, 49.9f, 12.5f, "G", "HANDFUL", 1f, 28f),
    SeedFood("walnuts", "Walnuts", "اخروٹ", "NUTS", 654f, 15.2f, 13.7f, 65.2f, 6.7f, "G", "HANDFUL", 1f, 28f),
    SeedFood("peanuts", "Peanuts", "مونگ پھلی", "NUTS", 567f, 25.8f, 16.1f, 49.2f, 8.5f, "G", "HANDFUL", 1f, 28f),
    SeedFood("samosa", "Samosa (fried)", "سموسہ", "SNACKS", 258f, 5f, 28f, 14f, 2.5f, "G", "PIECE", 1f, 60f),
    SeedFood("ghee", "Desi ghee", "دیسی گھی", "FATS", 900f, 0f, 0f, 100f, 0f, "G", "TBSP", 1f, 14f),
    SeedFood("cooking-oil", "Cooking oil", "کھانا پکانے کا تیل", "FATS", 884f, 0f, 0f, 100f, 0f, "G", "TBSP", 1f, 14f),
)

internal fun SeedFood.toEntity() = FoodItemEntity(
    name = name, caloriesPer100g = kcal, proteinPer100g = protein, carbsPer100g = carbs, fatPer100g = fat,
    isCustom = false, slug = slug, nameUr = nameUr, category = category, fiberPer100g = fiber,
    baseUnit = baseUnit, servingUnit = servingUnit, servingSize = servingSize, unitBaseAmount = unitBaseAmount,
    source = "ESTIMATE", isArchived = false
)
