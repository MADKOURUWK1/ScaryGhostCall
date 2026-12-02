package com.scaryghostcall.app.ai

import com.scaryghostcall.app.model.BrainMode
import com.scaryghostcall.app.model.CallMessage
import com.scaryghostcall.app.model.GhostAnimationState
import com.scaryghostcall.app.model.GhostReply
import kotlin.random.Random

/**
 * Fully offline, stateful Egyptian Arabic (Masri) conversational engine.
 * Tracks conversation memory (user's name, current topic, turn count, teasing level,
 * and previously used reply IDs) so multi-turn calls feel reactive and coherent.
 */
class EgyptianContextualBrain : GhostBrain {

    override val mode: BrainMode = BrainMode.CONTEXTUAL_ENGINE
    override val modelDisplayName: String? = null

    private data class ConversationMemory(
        var userName: String? = null,
        var turnCount: Int = 0,
        var lastIntent: String? = null,
        var lastSubTopic: String? = null,
        var teaseCount: Int = 0,
        var complimentCount: Int = 0,
        var discussedTopics: MutableSet<String> = mutableSetOf(),
        val usedKeys: MutableSet<String> = mutableSetOf()
    )

    private var memory = ConversationMemory()

    private val nameStopWords = setOf(
        "بخاف", "خايف", "خايفة", "تعبان", "تعبانة", "زهقان", "زهقانة",
        "جعان", "جعانة", "كويس", "كويسة", "تمام", "هنا", "جاي", "رايح",
        "فرحان", "مبسوط", "زعلان", "من", "في", "عايز", "عاوز", "مش", "مين"
    )

    override fun resetSession() {
        memory = ConversationMemory()
    }

    override fun generateCallGreeting(): GhostReply {
        val greetings = listOf(
            GhostReply(
                text = "ألووو؟ يا ساتر يا رب! إنت متصل بعفريت في نص الليل ليه؟ ما عندكش أصحاب ولا النت خلص؟",
                mood = GhostAnimationState.SURPRISED,
                detectedIntent = "greeting_open"
            ),
            GhostReply(
                text = "بوووو! اتخضيت صح؟ أصل كان لازم أعمل هيبة في الأول.. أهلا يا باشا، نورت الخط الساخن للمقابر!",
                mood = GhostAnimationState.LAUGHING,
                playLaughSfx = true,
                detectedIntent = "greeting_open"
            ),
            GhostReply(
                text = "ألو؟ إيه الرنة اللي تقطع الخلف دي؟ كنت لسه باخد غفوة في التابوت، خير يا سيدي عايز تخوف مين النهاردة؟",
                mood = GhostAnimationState.SPEAKING,
                detectedIntent = "greeting_open"
            ),
            GhostReply(
                text = "أهلا أهلا! ده إنت قلبك ميت بقى عشان تتصل بعفريت بنفسك! قولي اسمك إيه قبل ما أطلعلك من الشاشة!",
                mood = GhostAnimationState.LAUGHING,
                playLaughSfx = true,
                detectedIntent = "greeting_open"
            )
        )
        return greetings.random()
    }

    override fun generateSilenceCheckIn(attempt: Int): GhostReply {
        return if (attempt <= 1) {
            listOf(
                GhostReply(
                    text = "ألووو؟ روحت فين يا عم؟ الشبكة في المقابر وحشة ولا إنت خفت ومشيت؟",
                    mood = GhostAnimationState.LISTENING,
                    detectedIntent = "silence_checkin"
                ),
                GhostReply(
                    text = "يا عم رد عليا! سكتّ ليه؟ يكونش العفريت اللي وراك خطف الموبايل؟ بهزر متبصش!",
                    mood = GhostAnimationState.LAUGHING,
                    playLaughSfx = true,
                    detectedIntent = "silence_checkin"
                )
            ).random()
        } else {
            GhostReply(
                text = "واضح إنك بتفكر في كلام مهم.. لما تبقى جاهز دوس على زرار المايك وكلمني، أنا قاعد في الضلمة مش ورايا حاجة!",
                mood = GhostAnimationState.IDLE,
                detectedIntent = "silence_standby"
            )
        }
    }

    override suspend fun generateReply(userText: String, history: List<CallMessage>): GhostReply {
        val raw = userText.trim()
        val norm = ArabicTextNormalizer.normalize(raw)
        memory.turnCount++

        if (norm.isBlank()) {
            return GhostReply(
                text = "صوتك واطي أوي يا صاحبي، ده صوت إنسان ولا وش هوا؟ علي صوتك شوية!",
                mood = GhostAnimationState.LISTENING,
                detectedIntent = "empty"
            )
        }

        // 1. Extract user name if introduced
        extractUserName(raw, norm)?.let { detectedName ->
            memory.userName = detectedName
            memory.lastIntent = "name_intro"
            memory.lastSubTopic = "name"
            memory.discussedTopics.add("name")
            return pickUnique(
                keyPrefix = "name_intro",
                candidates = listOf(
                    GhostReply(
                        text = "عاش يا $detectedName! اسمك تقيل برضه.. بس على فكرة لو سمعت حد بينادي يا $detectedName بالليل، مش أنا.. ده ابن عمي الساكن في الدولاب!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "name_intro"
                    ),
                    GhostReply(
                        text = "أهلا يا $detectedName يا باشا! خلاص حفظت اسمك في سجل الأرواح، بقيت من العيلة عندنا في المقابر!",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "name_intro"
                    )
                )
            )
        }

        val nameTag = memory.userName?.let { " يا $it" } ?: " يا باشا"

        // 2. Recall user's name
        if (ArabicTextNormalizer.containsAny(norm, "اسمي ايه", "فاكر اسمي", "انا اسمي ايه", "قول اسمي")) {
            memory.lastIntent = "recall_name"
            return if (memory.userName != null) {
                GhostReply(
                    text = "طبعا فاكر! إنت ${memory.userName}، ده أنا ذاكرتي حديد مع إني متوفي من قرن ونص!",
                    mood = GhostAnimationState.LAUGHING,
                    playLaughSfx = true,
                    detectedIntent = "recall_name"
                )
            } else {
                GhostReply(
                    text = "إنت مقلتليش اسمك أصلا! فاكرني قاري فنجان ولا إيه؟ قولي اسمك إيه عشان أعرف بكلم مين!",
                    mood = GhostAnimationState.SURPRISED,
                    detectedIntent = "recall_name"
                )
            }
        }

        // 3. Conversational Follow-up ("ليه؟", "بجد؟", "احكيلي", "كمل")
        if (ArabicTextNormalizer.containsAny(
                norm, "ليه", "اشمعني", "بجد", "احكيلي", "كمل", "وبعدين", "حصل ايه", "يعني ايه"
            ) && norm.split(" ").size <= 4
        ) {
            return handleFollowUp(nameTag)
        }

        // 4. Goodbye / Ending call
        if (ArabicTextNormalizer.containsAny(
                norm, "سلام", "باي", "مع السلامه", "هقفل", "تصبح على خير", "تصبحو", "كفايه", "امشي", "اشوفك"
            )
        ) {
            memory.lastIntent = "goodbye"
            return pickUnique(
                keyPrefix = "goodbye",
                candidates = listOf(
                    GhostReply(
                        text = "هتقفل وتسيبني لوحدي في الضلمة$nameTag؟! ماشي.. بس لو لقيت كوباية الشاي اتحركت لوحدها بليل متستغربش!",
                        mood = GhostAnimationState.SURPRISED,
                        detectedIntent = "goodbye"
                    ),
                    GhostReply(
                        text = "تصبح على خير$nameTag! غطي رجلك كويس عشان في واحد صاحبي بيحب يزغزغ الناس اللي مش متغطية!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "goodbye"
                    )
                )
            )
        }

        // 5. Insult / Skepticism / "You're fake / AI / stupid"
        if (ArabicTextNormalizer.containsAny(
                norm, "غبي", "اهبل", "عبيط", "كذاب", "كداب", "مش حقيقي", "فيك", "تطبيق", "برنامج",
                "ذكاء اصطناعي", "روبوت", "بوت", "رخم", "دمك تقيل", "مقرف", "اخرس"
            )
        ) {
            memory.teaseCount++
            memory.lastIntent = "insult"
            memory.lastSubTopic = "offended_ghost"
            return if (memory.teaseCount >= 2) {
                GhostReply(
                    text = "لا ده إنت زودتها بقى$nameTag! أنا كنت بهزر معاك بس واضح إني لازم أطفي النور عندك وأعملك صوت هوا في السماعة.. خفت ولا لسه؟",
                    mood = GhostAnimationState.ANGRY,
                    detectedIntent = "insult_escalated"
                )
            } else {
                pickUnique(
                    keyPrefix = "insult",
                    candidates = listOf(
                        GhostReply(
                            text = "أنا برنامج ومش حقيقي؟! بذمتك في برنامج دمه خفيف زيي كده$nameTag؟ طب بص ورا كتفك الشمال.. بهزر بهزر متتخضش!",
                            mood = GhostAnimationState.ANGRY,
                            detectedIntent = "insult"
                        ),
                        GhostReply(
                            text = "عيب عليك$nameTag! أنا عفريت ابن ناس ومتربي في مقابر محترمة، بلاش قلة أدب أحسن أخلي منبهك يرن الساعة أربعة الفجر كل يوم!",
                            mood = GhostAnimationState.ANGRY,
                            detectedIntent = "insult"
                        )
                    )
                )
            }
        }

        // 6. Who are you / Identity
        if (ArabicTextNormalizer.containsAny(
                norm, "انت مين", "اسمك ايه", "مين معايا", "انت عفريت", "انت جني", "عفريت بجد", "ايه اصلك", "عمرك كام", "عندك كام سنه"
            )
        ) {
            memory.lastIntent = "identity"
            memory.lastSubTopic = "ghost_origin"
            memory.discussedTopics.add("identity")
            return pickUnique(
                keyPrefix = "identity",
                candidates = listOf(
                    GhostReply(
                        text = "أنا العفريت \"زغلول\"$nameTag، متوفي بقالي ٣٠٠ سنة بس لسه مواكب التكنولوجيا! إنت متصل بيا الساعة دي ليه، زهقان ولا جاي تطمن عليا؟",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "identity"
                    ),
                    GhostReply(
                        text = "أنا عفريت يا حبيبي! مسجل في نقابة الأشباح درجة أولى، وشغال شيفت بليل في تخويف الناس اللي بتفتح التلاجة بعد نص الليل!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "identity"
                    ),
                    GhostReply(
                        text = "اسمي زغلول.. عمري حوالي ٤٠٠ سنة بس بشرتي لسه نضرة عشان مفيش شمس في التابوت!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "identity"
                    )
                )
            )
        }

        // 7. Where do you live
        if (ArabicTextNormalizer.containsAny(
                norm, "ساكن فين", "عايش فين", "مكانك فين", "انت فين", "عنوانك", "بيتك فين", "قاعد فين"
            )
        ) {
            memory.lastIntent = "location"
            memory.lastSubTopic = "old_rent_tomb"
            memory.discussedTopics.add("location")
            return pickUnique(
                keyPrefix = "location",
                candidates = listOf(
                    GhostReply(
                        text = "في المقابر يا باشا، إيجار قديم.. ومش ناوي أسيب الشقة لو السما انطبقت على الأرض!",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "location"
                    ),
                    GhostReply(
                        text = "حاليا في الأوضة اللي جنبك.. لأ بهزر، قاعد في قبر بحري على ناصيتين، تهوية طبيعية والضلمة ١٠ على ١٠!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "location"
                    ),
                    GhostReply(
                        text = "كنت ساكن في شقة مسكونة في وسط البلد، بس الإيجار غلي عليا فنقلت ورا التلاجة في شقتكم.. مريحة وبتدفّي في الشتا!",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "location"
                    )
                )
            )
        }

        // 8. Do you get scared / Are you scary
        if (ArabicTextNormalizer.containsAny(
                norm, "بتخاف", "خايف", "خفت", "بخاف", "مرعب", "بتخوف", "مرعوب", "رعب", "خوفتني"
            )
        ) {
            memory.lastIntent = "fear"
            memory.lastSubTopic = "electricity_bill"
            memory.discussedTopics.add("fear")
            return pickUnique(
                keyPrefix = "fear",
                candidates = listOf(
                    GhostReply(
                        text = "أنا؟! ده أنا اللي بخوف الناس.. بس بصراحة بخاف من فاتورة الكهربا، ومن أمي لما تمسك الشبشب في العالم السفلي!",
                        mood = GhostAnimationState.SURPRISED,
                        detectedIntent = "fear"
                    ),
                    GhostReply(
                        text = "لو إنت خفت$nameTag قولي عشان أهدي اللعب شوية.. بس أنا عن نفسي بترعب من المكنسة بالكهربا، بتشفط الواحد ومابترحمش!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "fear"
                    ),
                    GhostReply(
                        text = "أخاف من إيه يا عم؟ ده أنا لو بصيت في المراية الصبح بتخض من نفسي وارجع أنام تاني!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "fear"
                    )
                )
            )
        }

        // 9. How are you / What are you doing
        if (ArabicTextNormalizer.containsAny(
                norm, "عامل ايه", "اخبارك", "ازيك", "بتعمل ايه", "ايه الاخبار", "كله تمام", "احوالك", "صحتك"
            )
        ) {
            memory.lastIntent = "how_are_you"
            memory.lastSubTopic = "coffin_chill"
            memory.discussedTopics.add("how_are_you")
            return pickUnique(
                keyPrefix = "how_are_you",
                candidates = listOf(
                    GhostReply(
                        text = "كنت نايم في التابوت، بس واضح إن مفيش حد بيسيبنا في حالنا! أخبارك إنت إيه$nameTag؟",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "how_are_you"
                    ),
                    GhostReply(
                        text = "تمام والله، كنت قاعد بشرب شاي نعناع على باب المقبرة وبتفرج على أفلام رعب عشان أضحك على التمثيل بتاع البني آدمين!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "how_are_you"
                    ),
                    GhostReply(
                        text = "شوية روماتيزم في العظم الشفاف عشان الرطوبة، غير كده زي الفل وبخوف زي ما إنت شايف!",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "how_are_you"
                    )
                )
            )
        }

        // 10. Jokes / Laugh
        if (ArabicTextNormalizer.containsAny(
                norm, "نكته", "ضحكني", "قول نكته", "هزار", "هزر", "اضحك", "فرفش"
            )
        ) {
            memory.lastIntent = "joke"
            memory.lastSubTopic = "ghost_joke"
            return pickUnique(
                keyPrefix = "joke",
                candidates = listOf(
                    GhostReply(
                        text = "اسمع دي: مرة عفريت راح يخطب عفريتة، أبوها طلب منه مهر ٣ أوض مسكونين وصالة بتصفر بالليل! هههه وحشة صح؟",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "joke"
                    ),
                    GhostReply(
                        text = "مرة شبح دخل الامتحان.. جاب صفر عشان كان حالل الأسئلة بحبر شفاف! أضحك أضحك عشان خاطري مكسوف أموت تاني!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "joke"
                    ),
                    GhostReply(
                        text = "مرة عفريت جاله برد.. بقى يطلع صوت \"بووو.. هاتشوو\" فالمسكونين طلعوله كلينكس بدل ما يخافوا!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "joke"
                    )
                )
            )
        }

        // 11. Food / Egyptian Cuisine
        if (ArabicTextNormalizer.containsAny(
                norm, "اكل", "جعان", "كشري", "شاي", "قهوه", "فطار", "غدا", "عشا", "فول", "طعميه", "بيتزا", "مكرونه", "بطني"
            )
        ) {
            memory.lastIntent = "food"
            memory.lastSubTopic = "koshary_craving"
            return pickUnique(
                keyPrefix = "food",
                candidates = listOf(
                    GhostReply(
                        text = "يا سلام لو تطلبلي طبق كشري من أبو طارق بالدقة والشطة$nameTag! المشكلة إن الأكل بينزل من بطني ع الأرض ع طول عشان معنديش معدة!",
                        mood = GhostAnimationState.SURPRISED,
                        detectedIntent = "food"
                    ),
                    GhostReply(
                        text = "تصدق نفسي في سندوتشين فول وطعمية وكوباية شاي بالنعناع، بس الدليفري أول ما بيشوف عنوان \"الترب\" بيكنسل الأوردر!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "food"
                    )
                )
            )
        }

        // 12. Money / Economy / Work
        if (ArabicTextNormalizer.containsAny(
                norm, "فلوس", "شغل", "مرتب", "جنيه", "دولار", "سلفني", "ايجار", "كهربا", "غالي", "بتشتغل"
            )
        ) {
            memory.lastIntent = "money"
            memory.lastSubTopic = "electricity_bill"
            return pickUnique(
                keyPrefix = "money",
                candidates = listOf(
                    GhostReply(
                        text = "إنت جاي تستلف من عفريت$nameTag؟! ده أنا باخد مرتبي بالبلح ولسه عليا ٣ أقساط تابوت!",
                        mood = GhostAnimationState.SURPRISED,
                        detectedIntent = "money"
                    ),
                    GhostReply(
                        text = "شغال فريلانس ترهيب وتخويف بالقطعة، بس السوق نايم اليومين دول.. الناس بقت تتفرج ع الأخبار بتخاف لوحدها من غيرنا!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "money"
                    )
                )
            )
        }

        // 13. Love / Marriage / Friends / Boredom
        if (ArabicTextNormalizer.containsAny(
                norm, "بحبك", "متجوز", "سنجل", "مرتبط", "حب", "جواز", "زهقان", "ملل", "وحيد", "اصحاب"
            )
        ) {
            memory.lastIntent = "love_social"
            memory.lastSubTopic = "ghost_ex"
            return pickUnique(
                keyPrefix = "love_social",
                candidates = listOf(
                    GhostReply(
                        text = "لا يا عم، خطبت عفريتة قبل كده بس سابتني.. اختفت فجأة في الهوا! طلعت بتعمل جوستينج بجد!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "love_social"
                    ),
                    GhostReply(
                        text = "زهقان ليه بس$nameTag؟ إنت معاك عفريت لايف كوتش أهوه! قولي مين مضايقك وأنا أطلعله في الحلم أقوله ينام بدري!",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "love_social"
                    )
                )
            )
        }

        // 14. Compliments
        if (ArabicTextNormalizer.containsAny(
                norm, "جامد", "عسل", "دمك خفيف", "لذيذ", "كيوت", "شاطر", "حلو", "بحب كلامك", "مضحك"
            )
        ) {
            memory.complimentCount++
            memory.lastIntent = "compliment"
            return pickUnique(
                keyPrefix = "compliment",
                candidates = listOf(
                    GhostReply(
                        text = "بس بس بتكسفني$nameTag! خدودي الشفافة احمرت.. مع إن المفروض أبقى مخيف وكده يعني!",
                        mood = GhostAnimationState.SURPRISED,
                        detectedIntent = "compliment"
                    ),
                    GhostReply(
                        text = "طبعا يا ابني، ده أنا واخد شهادة الأيزو في خفة الدم والرعب الشيك!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "compliment"
                    )
                )
            )
        }

        // 15. Late night / Sleep
        if (ArabicTextNormalizer.containsAny(
                norm, "نام", "نوم", "صاحي", "سهران", "الساعه", "الفجر", "ليل", "تعبان", "نعسان"
            )
        ) {
            memory.lastIntent = "sleep"
            memory.lastSubTopic = "night_schedule"
            return pickUnique(
                keyPrefix = "sleep",
                candidates = listOf(
                    GhostReply(
                        text = "المصريين مابيناموش قبل أربعة الفجر، فبقينا إحنا العفاريت بنسهر على الفاضي! روح نام$nameTag قبل ما يطلعلك هالات سودة زيّي!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "sleep"
                    ),
                    GhostReply(
                        text = "الليل ده وقت الذروة بتاعي! الساعة تلاتة الفجر بيبقى عندي ٣ مكالمات و٤ تخويفات في العمارة اللي جنبك!",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "sleep"
                    )
                )
            )
        }

        // 16. Ghost abilities / Magic / Powers
        if (ArabicTextNormalizer.containsAny(
                norm, "بتختفي", "بتطير", "سحر", "قدرات", "بتعمل ايه", "تقدر", "بتشوفني", "شايفني", "اطلعلي"
            )
        ) {
            memory.lastIntent = "powers"
            memory.lastSubTopic = "ghost_powers"
            return pickUnique(
                keyPrefix = "powers",
                candidates = listOf(
                    GhostReply(
                        text = "أنا أقدر أعدي من الحيطان، أطفي اللمبة بعيني، وأخلي التلفزيون يفتح على قناة طبخ لوحده! بس ساعات بخبط في الباب لو نسيت أعمل نفسي شبح!",
                        mood = GhostAnimationState.LAUGHING,
                        playLaughSfx = true,
                        detectedIntent = "powers"
                    ),
                    GhostReply(
                        text = "تؤمر بحاجة$nameTag؟ عايزني أطيرلك المخدة ولا أعملك كوباية مية لوحدها؟ بس خلي بالك أنا بتعب بسرعة معنديش لياقة!",
                        mood = GhostAnimationState.SPEAKING,
                        detectedIntent = "powers"
                    )
                )
            )
        }

        // 17. Greeting mid-call
        if (ArabicTextNormalizer.containsAny(norm, "اهلا", "السلام عليكم", "الو", "صباح", "مساء", "هاي", "هلو")) {
            val repeatNote = if (memory.turnCount > 2) "إنت بتسلم عليا تاني$nameTag؟ ده إنت مصمم تفتح كلام بقى! " else ""
            return GhostReply(
                text = "${repeatNote}أهلا بيك$nameTag! قولي جاي تسأل في إيه، ده الخط الساخن للعفاريت مفتوح ٢٤ ساعة!",
                mood = GhostAnimationState.SPEAKING,
                detectedIntent = "greeting_mid"
            )
        }

        // 18. Protection / Religion mention (playful comedic reaction)
        if (ArabicTextNormalizer.containsAny(norm, "بسم الله", "اعوذ", "قران", "ربنا")) {
            return GhostReply(
                text = "إحم.. إحنا بنتكلم ودي يا عم$nameTag! أنا عفريت مسالم وطيب وماليش في الأذية خالص، بلاش فجأة كده!",
                mood = GhostAnimationState.SURPRISED,
                detectedIntent = "spiritual_flinch"
            )
        }

        // 19. Contextual Domain Hints (Football, Weather, Exams, Phone)
        if (ArabicTextNormalizer.containsAny(norm, "اهلي", "زمالك", "كوره", "ماتش", "محمد صلاح")) {
            return GhostReply(
                text = "كورة إيه$nameTag! أنا بشجع منتخب المقابر، حارس المرمى عندنا مابيعديش منه ولا شبح!",
                mood = GhostAnimationState.LAUGHING,
                playLaughSfx = true,
                detectedIntent = "football"
            )
        }

        if (ArabicTextNormalizer.containsAny(norm, "مذاكره", "امتحان", "كليه", "مدرسه", "جامعه")) {
            return GhostReply(
                text = "يا ساتر! الامتحان أرعب مني شخصيا$nameTag! روح ذاكر كلمتين أحسن ما تسقط وتيجي تعيطلي في التابوت!",
                mood = GhostAnimationState.SURPRISED,
                detectedIntent = "study"
            )
        }

        if (ArabicTextNormalizer.containsAny(norm, "حر", "برد", "جو", "شتا", "صيف")) {
            return GhostReply(
                text = "الجو عندنا في العالم السفلي يا إما تلاجة يا إما فرن بلدي، التكييف بايظ بقاله ميت سنة!",
                mood = GhostAnimationState.SPEAKING,
                detectedIntent = "weather"
            )
        }

        // 20. Intelligent Contextual Reflection Fallback (references what the user actually said)
        val snippet = raw.take(38).let { if (raw.length > 38) "$it..." else it }
        memory.lastIntent = "contextual_fallback"
        return pickUnique(
            keyPrefix = "fallback",
            candidates = listOf(
                GhostReply(
                    text = "يعني إنت بتقولي \"$snippet\" وأنا عفريت قاعد في الضلمة مفروض أرد أقولك إيه$nameTag؟ بس كلامك يقلق صراحة!",
                    mood = GhostAnimationState.THINKING,
                    detectedIntent = "fallback_reflect"
                ),
                GhostReply(
                    text = "والله يا$nameTag موضوع \"$snippet\" ده محتاج قعدة شاي في الترب عشان نفهمه.. احكيلي أكتر كده، ناوي على إيه؟",
                    mood = GhostAnimationState.SPEAKING,
                    detectedIntent = "fallback_curious"
                ),
                GhostReply(
                    text = "بصراحة$nameTag دي أول مرة إنسان يكلمني في حكاية \"$snippet\" دي! إنت غريب أطوار أكتر من العفاريت نفسها!",
                    mood = GhostAnimationState.LAUGHING,
                    playLaughSfx = true,
                    detectedIntent = "fallback_laugh"
                )
            )
        )
    }

    private fun handleFollowUp(nameTag: String): GhostReply {
        return when (memory.lastSubTopic) {
            "electricity_bill" -> GhostReply(
                text = "أيوة بجد! المحصل قالي إنت بتنور في الضلمة ليه بالليل؟ حسب عليا استهلاك شبح تجاري ٣٠٠٠ جنيه!",
                mood = GhostAnimationState.SURPRISED,
                detectedIntent = "followup_bill"
            )
            "old_rent_tomb" -> GhostReply(
                text = "أصل العقد مكتوب من سنة ١٨٩٠ بالريشة والحبر$nameTag، حتى السمسار طلع جدي الرابع ومش راضي يطلعني!",
                mood = GhostAnimationState.LAUGHING,
                playLaughSfx = true,
                detectedIntent = "followup_rent"
            )
            "ghost_ex" -> GhostReply(
                text = "كنا خارجين نشرب سحلب في المقابر، بصيت ورايا لقيتها اتبخرت وسابت الفاتورة عليا.. شوفت الندالة؟!",
                mood = GhostAnimationState.ANGRY,
                detectedIntent = "followup_ex"
            )
            "koshary_craving" -> GhostReply(
                text = "ده غير الشطة يا عم، لو كلت شطة بتطلع من وداني على شكل دخان أزرق، شكلي بيبقى مسخرة قدام الأشباح!",
                mood = GhostAnimationState.LAUGHING,
                playLaughSfx = true,
                detectedIntent = "followup_food"
            )
            "ghost_powers" -> GhostReply(
                text = "مرة جيت أخوف واحد بالليل وفتحتله باب الدولاب، طلع بيقولي نورت يا خويا اقفل الباب عشان البرد.. هيبتي راحت!",
                mood = GhostAnimationState.LAUGHING,
                playLaughSfx = true,
                detectedIntent = "followup_powers"
            )
            else -> GhostReply(
                text = "عشان الحياة في عالم الأشباح كلها مقالب وملل$nameTag! إنت بقى حكايتك إيه، إيه اللي مصحيك لحد دلوقتي؟",
                mood = GhostAnimationState.SPEAKING,
                detectedIntent = "followup_general"
            )
        }
    }

    private fun extractUserName(raw: String, norm: String): String? {
        val prefixes = listOf("انا اسمي ", "اسمي ", "ينادوني ", "ناديني ", "اسمي هو ", "انا ")
        for (prefix in prefixes) {
            if (norm.startsWith(prefix)) {
                val remainder = raw.trim().split(Regex("\\s+"))
                val prefixWordCount = prefix.trim().split(Regex("\\s+")).size
                val candidate = remainder.getOrNull(prefixWordCount)?.replace(Regex("[^\\p{L}]"), "") ?: return null
                val normCandidate = ArabicTextNormalizer.normalize(candidate)
                if (candidate.length in 2..16 && normCandidate !in nameStopWords) {
                    return candidate
                }
            }
        }
        return null
    }

    private fun pickUnique(keyPrefix: String, candidates: List<GhostReply>): GhostReply {
        val unused = candidates.withIndex().filter { (idx, _) ->
            "${keyPrefix}_$idx" !in memory.usedKeys
        }
        val chosen = if (unused.isNotEmpty()) {
            unused[Random.nextInt(unused.size)]
        } else {
            // Reset prefix keys once exhausted so conversation keeps flowing
            memory.usedKeys.removeAll { it.startsWith("${keyPrefix}_") }
            val idx = Random.nextInt(candidates.size)
            IndexedValue(idx, candidates[idx])
        }
        memory.usedKeys.add("${keyPrefix}_${chosen.index}")
        return chosen.value
    }
}
