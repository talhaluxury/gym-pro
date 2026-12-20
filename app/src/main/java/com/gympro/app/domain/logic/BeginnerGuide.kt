package com.gympro.app.domain.logic

/** Language of the beginner coach text. Independent of the app language so a user can read Urdu inside an English app. */
enum class CoachLanguage(val code: String) {
    ENGLISH("en"), URDU("ur");

    companion object {
        fun from(code: String?): CoachLanguage = values().firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class Bilingual(val en: String, val ur: String) {
    fun get(language: CoachLanguage): String = if (language == CoachLanguage.URDU) ur else en
}

data class GlossaryEntry(val term: Bilingual, val meaning: Bilingual)

data class GuideTopic(val id: String, val title: Bilingual, val points: List<Bilingual>)

/**
 * Plain-language coaching for beginners, offline and in English and Urdu. It is general guidance, not medical advice,
 * and always errs on the side of lighter weights and stopping when something feels wrong.
 */
object BeginnerGuide {

    val glossary: List<GlossaryEntry> = listOf(
        GlossaryEntry(
            Bilingual("Rep (repetition)", "ریپ (دہرائی)"),
            Bilingual("One full movement of an exercise, for example one push-up.", "کسی ورزش کی ایک مکمل حرکت، جیسے ایک پش اپ۔")
        ),
        GlossaryEntry(
            Bilingual("Set", "سیٹ"),
            Bilingual("A group of reps done one after another without stopping.", "ریپس کا ایک گروپ جو بغیر رکے ایک کے بعد ایک کیے جائیں۔")
        ),
        GlossaryEntry(
            Bilingual("Rest", "آرام"),
            Bilingual("A break between sets so your muscles can recover.", "سیٹس کے درمیان وقفہ تاکہ پٹھے سنبھل سکیں۔")
        ),
        GlossaryEntry(
            Bilingual("Weight (load)", "وزن (لوڈ)"),
            Bilingual("How heavy the dumbbell, bar or machine setting is.", "ڈمبل، بار یا مشین کا وزن۔")
        ),
        GlossaryEntry(
            Bilingual("Form", "فارم"),
            Bilingual("The correct, safe way to move during an exercise.", "ورزش کے دوران حرکت کرنے کا درست اور محفوظ طریقہ۔")
        ),
        GlossaryEntry(
            Bilingual("Warm-up", "وارم اپ"),
            Bilingual("Light movement before training to get your body ready.", "ورزش سے پہلے ہلکی حرکت تاکہ جسم تیار ہو جائے۔")
        ),
        GlossaryEntry(
            Bilingual("Cool-down", "کول ڈاؤن"),
            Bilingual("Slow movement and gentle stretching after training.", "ورزش کے بعد آہستہ حرکت اور نرم سٹریچنگ۔")
        ),
        GlossaryEntry(
            Bilingual("Muscle group", "پٹھوں کا گروپ"),
            Bilingual("The part of the body an exercise works, such as chest or legs.", "جسم کا وہ حصہ جس پر ورزش کام کرتی ہے، جیسے سینہ یا ٹانگیں۔")
        ),
        GlossaryEntry(
            Bilingual("Cardio", "کارڈیو"),
            Bilingual("Exercise that raises your heart rate, like walking fast or cycling.", "ایسی ورزش جو دل کی دھڑکن بڑھائے، جیسے تیز چلنا یا سائیکلنگ۔")
        )
    )

    val topics: List<GuideTopic> = listOf(
        GuideTopic(
            "warmup",
            Bilingual("Warm-up (5 to 10 minutes)", "وارم اپ (5 سے 10 منٹ)"),
            listOf(
                Bilingual("Start with 5 minutes of easy walking or cycling.", "5 منٹ آرام سے چہل قدمی یا سائیکلنگ سے شروع کریں۔"),
                Bilingual(
                    "Do light arm circles, leg swings and bodyweight squats.",
                    "بازوؤں کے ہلکے گھماؤ، ٹانگوں کے جھولے اور بغیر وزن کے سکواٹس کریں۔"
                ),
                Bilingual(
                    "Before your first real exercise, do 1 or 2 easy sets with a very light weight.",
                    "پہلی اصل ورزش سے پہلے بہت ہلکے وزن کے ساتھ 1 سے 2 آسان سیٹ کریں۔"
                ),
                Bilingual("You should feel warmer, not tired.", "آپ کو گرمی محسوس ہونی چاہیے، تھکن نہیں۔")
            )
        ),
        GuideTopic(
            "cooldown",
            Bilingual("Cool-down (5 minutes)", "کول ڈاؤن (5 منٹ)"),
            listOf(
                Bilingual(
                    "Walk slowly for 3 to 5 minutes until your breathing is calm.",
                    "3 سے 5 منٹ آہستہ چلیں جب تک سانس معمول پر نہ آ جائے۔"
                ),
                Bilingual(
                    "Gently stretch the muscles you trained and hold each stretch for 20 to 30 seconds.",
                    "جن پٹھوں پر کام کیا ہے انہیں نرمی سے کھینچیں اور ہر سٹریچ 20 سے 30 سیکنڈ روکیں۔"
                ),
                Bilingual(
                    "Stretch only until you feel a mild pull, never pain.",
                    "صرف ہلکی کھچاوٹ محسوس ہونے تک کھینچیں، درد تک نہیں۔"
                ),
                Bilingual("Drink some water.", "تھوڑا پانی پئیں۔")
            )
        ),
        GuideTopic(
            "weight",
            Bilingual("How to choose a starting weight", "شروع کا وزن کیسے چنیں"),
            listOf(
                Bilingual(
                    "Pick a weight you could lift about 12 to 15 times with good form, so that after your last rep you feel you could do 3 or 4 more.",
                    "ایسا وزن چنیں جو آپ درست فارم کے ساتھ تقریباً 12 سے 15 بار اٹھا سکیں، اور آخری ریپ کے بعد بھی لگے کہ 3 سے 4 ریپس مزید ہو سکتے تھے۔"
                ),
                Bilingual(
                    "If you cannot do 8 reps with good form, the weight is too heavy. Lower it.",
                    "اگر آپ درست فارم کے ساتھ 8 ریپس بھی نہیں کر سکتے تو وزن زیادہ ہے، اسے کم کریں۔"
                ),
                Bilingual(
                    "If it still feels very easy after the last rep, add the smallest step next time.",
                    "اگر آخری ریپ کے بعد بھی بہت آسان لگے تو اگلی بار سب سے چھوٹا اضافہ کریں۔"
                ),
                Bilingual(
                    "Increase slowly, a little at a time over weeks, never in one big jump.",
                    "وزن آہستہ آہستہ بڑھائیں، ہفتوں میں تھوڑا تھوڑا، ایک دم بڑی چھلانگ سے نہیں۔"
                ),
                Bilingual(
                    "Never lift a weight that makes you hold your breath, shake badly or lose control.",
                    "ایسا وزن کبھی نہ اٹھائیں جس میں سانس رک جائے، جسم بہت کانپے یا کنٹرول ختم ہو جائے۔"
                ),
                Bilingual(
                    "Machines and dumbbells are safer to learn with than a heavy barbell.",
                    "شروع میں بھاری بار کے بجائے مشینوں اور ڈمبلز سے سیکھنا زیادہ محفوظ ہے۔"
                )
            )
        ),
        GuideTopic(
            "form",
            Bilingual("Proper form and breathing", "درست فارم اور سانس"),
            listOf(
                Bilingual(
                    "Move slowly and under control: about 2 seconds up and 2 to 3 seconds down.",
                    "آہستہ اور کنٹرول کے ساتھ حرکت کریں: اوپر جانے میں تقریباً 2 سیکنڈ اور نیچے آنے میں 2 سے 3 سیکنڈ۔"
                ),
                Bilingual(
                    "Breathe out when you push or lift (the hard part) and breathe in when you lower.",
                    "زور لگاتے وقت (مشکل حصے میں) سانس باہر نکالیں اور نیچے آتے وقت سانس اندر لیں۔"
                ),
                Bilingual("Never hold your breath.", "سانس کبھی نہ روکیں۔"),
                Bilingual(
                    "Keep your back straight and your stomach muscles gently tight.",
                    "کمر سیدھی رکھیں اور پیٹ کے پٹھے ہلکے سخت رکھیں۔"
                ),
                Bilingual(
                    "If you cannot keep your form, stop the set and rest.",
                    "اگر فارم برقرار نہ رہے تو سیٹ روک دیں اور آرام کریں۔"
                ),
                Bilingual(
                    "If you are unsure, ask a trainer to check your form.",
                    "اگر یقین نہ ہو تو کسی ٹرینر سے اپنی فارم چیک کروائیں۔"
                )
            )
        ),
        GuideTopic(
            "recovery",
            Bilingual("Rest and recovery", "آرام اور ریکوری"),
            listOf(
                Bilingual(
                    "Rest 60 to 90 seconds between sets, or as the timer says.",
                    "سیٹس کے درمیان 60 سے 90 سیکنڈ آرام کریں، یا ٹائمر کے مطابق۔"
                ),
                Bilingual(
                    "Give a muscle group at least one full day of rest before training it hard again.",
                    "کسی پٹھوں کے گروپ کو دوبارہ سخت ورزش دینے سے پہلے کم از کم ایک پورا دن آرام دیں۔"
                ),
                Bilingual("Sleep 7 to 9 hours and drink enough water.", "7 سے 9 گھنٹے سوئیں اور کافی پانی پئیں۔"),
                Bilingual(
                    "Mild muscle soreness for a day or two is normal. Sharp or joint pain is not: stop and rest.",
                    "ایک دو دن ہلکی پٹھوں کی دکھن عام ہے۔ تیز درد یا جوڑوں کا درد عام نہیں: رک جائیں اور آرام کریں۔"
                )
            )
        ),
        GuideTopic(
            "safety",
            Bilingual("When to stop", "کب رک جانا چاہیے"),
            listOf(
                Bilingual(
                    "Stop if you feel sharp pain, dizziness, chest discomfort or trouble breathing.",
                    "تیز درد، چکر، سینے میں تکلیف یا سانس لینے میں دشواری ہو تو رک جائیں۔"
                ),
                Bilingual(
                    "Do not push through pain. Tired muscles are normal, pain is not.",
                    "درد کے باوجود ورزش جاری نہ رکھیں۔ تھکے ہوئے پٹھے عام بات ہے، درد نہیں۔"
                ),
                Bilingual(
                    "If symptoms continue after resting, talk to a doctor.",
                    "اگر آرام کے بعد بھی علامات رہیں تو ڈاکٹر سے بات کریں۔"
                ),
                Bilingual(
                    "This app is not a medical tool and cannot diagnose anything.",
                    "یہ ایپ طبی آلہ نہیں ہے اور کوئی تشخیص نہیں کر سکتی۔"
                )
            )
        )
    )

    /** Two or three simple sentences about doing this kind of exercise, including how to breathe. */
    fun cueFor(muscleGroup: String): Bilingual = when (muscleGroup.uppercase()) {
        "CHEST" -> Bilingual(
            "Keep your shoulder blades pulled back and your feet steady. Push away slowly and breathe out; come back slowly and breathe in.",
            "کندھوں کو پیچھے کھینچ کر رکھیں اور پاؤں مضبوطی سے جمائیں۔ آہستہ سے آگے دھکیلیں اور سانس باہر نکالیں؛ آہستہ واپس آئیں اور سانس اندر لیں۔"
        )
        "BACK" -> Bilingual(
            "Start by pulling your shoulder blades together, then bend your elbows. Keep your back straight and do not swing your body. Breathe out as you pull.",
            "پہلے کندھوں کے بلیڈز کو قریب لائیں، پھر کہنیاں موڑیں۔ کمر سیدھی رکھیں اور جسم کو جھٹکے نہ دیں۔ کھینچتے وقت سانس باہر نکالیں۔"
        )
        "SHOULDERS" -> Bilingual(
            "Keep your stomach muscles tight and do not arch your lower back. Lift smoothly without shrugging toward your ears. Breathe out as you lift.",
            "پیٹ کے پٹھے سخت رکھیں اور کمر کو زیادہ نہ موڑیں۔ کندھوں کو کانوں کی طرف اچکائے بغیر ہموار انداز میں اٹھائیں۔ اٹھاتے وقت سانس باہر نکالیں۔"
        )
        "BICEPS" -> Bilingual(
            "Keep your elbows close to your sides and do not swing. Curl up slowly while breathing out and lower even more slowly.",
            "کہنیاں پہلوؤں کے قریب رکھیں اور جھولیں نہیں۔ سانس باہر نکالتے ہوئے آہستہ اوپر لائیں اور اس سے بھی آہستہ نیچے لے جائیں۔"
        )
        "TRICEPS" -> Bilingual(
            "Keep your elbows steady and pointing forward. Straighten your arms slowly without locking the elbows hard. Breathe out as you straighten.",
            "کہنیاں مستحکم اور آگے کی طرف رکھیں۔ بازو آہستہ سیدھے کریں اور کہنیوں کو زور سے لاک نہ کریں۔ سیدھا کرتے وقت سانس باہر نکالیں۔"
        )
        "FOREARMS" -> Bilingual(
            "Use a light weight and move your wrists slowly through a comfortable range. Breathe normally.",
            "ہلکا وزن استعمال کریں اور کلائیوں کو آرام دہ حد تک آہستہ حرکت دیں۔ عام انداز میں سانس لیں۔"
        )
        "LEGS" -> Bilingual(
            "Keep your feet flat and your knees pointing the same way as your toes. Keep your chest up and your back straight. Breathe in going down and breathe out standing up.",
            "پاؤں زمین پر پورے رکھیں اور گھٹنے پاؤں کی انگلیوں کی سمت میں رکھیں۔ سینہ اوپر اور کمر سیدھی رکھیں۔ نیچے جاتے وقت سانس اندر لیں، کھڑے ہوتے وقت باہر نکالیں۔"
        )
        "ABS" -> Bilingual(
            "Move slowly and do not pull on your neck. Breathe out as you tighten your stomach and breathe in as you relax.",
            "آہستہ حرکت کریں اور گردن کو نہ کھینچیں۔ پیٹ سخت کرتے وقت سانس باہر نکالیں، ڈھیلا کرتے وقت اندر لیں۔"
        )
        "CARDIO" -> Bilingual(
            "Start at an easy pace where you could still talk. Speed up slowly. Slow down if you feel breathless or dizzy.",
            "آسان رفتار سے شروع کریں جس میں آپ بات کر سکیں۔ رفتار آہستہ بڑھائیں۔ سانس پھولے یا چکر آئے تو رفتار کم کر دیں۔"
        )
        else -> Bilingual(
            "Use a light weight first and learn the movement slowly. Keep your back straight and breathe steadily; never hold your breath.",
            "پہلے ہلکا وزن استعمال کریں اور حرکت آہستہ سیکھیں۔ کمر سیدھی رکھیں اور سانس مستقل رکھیں؛ سانس کبھی نہ روکیں۔"
        )
    }

    /** Explains "3 sets of 10 reps" in simple words. */
    fun targetExplainer(sets: Int, reps: Int): Bilingual = Bilingual(
        "Do $reps reps, then rest, then repeat. In total, do this $sets times.",
        "$reps بار کریں، پھر آرام کریں، پھر دوبارہ کریں۔ کل $sets بار کریں۔"
    )

    val timedExplainer: Bilingual = Bilingual(
        "This exercise is timed. Keep going for the target time, and stop early if your form slips.",
        "یہ ورزش وقت کے حساب سے ہے۔ مقررہ وقت تک جاری رکھیں، اور فارم بگڑے تو پہلے رک جائیں۔"
    )
}
