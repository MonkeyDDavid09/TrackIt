package io.github.monkeyddavid09.trackit.data

/**
 * Curated cinematic universes (alpha13).
 *
 * Why curated: Wikidata mixes DC continuities into one series (every
 * Batman film together), caps universe members, and its series
 * ordinals put Avengers: Doomsday right after Endgame. Rohit asked for
 * accuracy: explorable universes with EVERY project, correct watch
 * order, and for complex franchises like DC only the universe that
 * specific project belongs to. These lists are curated from Marvel /
 * DC phase & timeline listings (researched 2027-01-02); chronological
 * order for the MCU is Marvel's published Disney+ timeline order.
 * Upcoming projects are labelled, never presented as released.
 * Anything not curated falls back to the Wikidata franchise route.
 */
object Universes {

    private fun m(
        title: String, year: Int, imdb: String? = null,
        type: String = "movie", group: String = "",
        chrono: Int? = null, note: String? = null,
    ) = FranchiseMember(
        qid = imdb ?: "curated:" + title.lowercase().replace(Regex("[^a-z0-9]+"), "-"),
        title = title, year = year, imdb = imdb, type = type,
        group = group, chronoOrder = chrono, note = note,
    )

    private fun universe(
        id: String, name: String, subtitle: String,
        members: List<FranchiseMember>,
    ): FranchiseRail = FranchiseRail(
        name = name,
        members = members.mapIndexed { i, member ->
            // Seasons of one show share an IMDb id; qid must stay unique
            // per project or distinctBy would drop a season.
            member.copy(releaseOrder = i + 1, qid = member.qid + "#" + (i + 1))
        },
        id = id, subtitle = subtitle, source = "Curated universe list",
    )

    // -----------------------------------------------------------------
    // Marvel Cinematic Universe — every film, Disney+ series, special
    // and One-Shot, grouped by phase/saga; Netflix Defenders (canon in
    // Marvel's timeline) and legacy Marvel TV as their own groups.
    // -----------------------------------------------------------------
    private val mcu = universe(
        "mcu", "Marvel Cinematic Universe",
        "Infinity Saga · Multiverse Saga",
        listOf(
            // Phase One
            m("Iron Man", 2008, "tt0371746", group = "Phase One · Infinity Saga", chrono = 5),
            m("The Incredible Hulk", 2008, "tt0800080", group = "Phase One · Infinity Saga", chrono = 7),
            m("Iron Man 2", 2010, "tt1228705", group = "Phase One · Infinity Saga", chrono = 6),
            m("Thor", 2011, "tt0800369", group = "Phase One · Infinity Saga", chrono = 9),
            m("Captain America: The First Avenger", 2011, "tt0458339", group = "Phase One · Infinity Saga", chrono = 2),
            m("Marvel One-Shot: The Consultant", 2011, "tt2011118", "special", "Phase One · Infinity Saga", chrono = 10),
            m("Marvel One-Shot: A Funny Thing Happened on the Way to Thor's Hammer", 2011, "tt2011109", "special", "Phase One · Infinity Saga", chrono = 8),
            m("The Avengers", 2012, "tt0848228", group = "Phase One · Infinity Saga", chrono = 11),
            m("Marvel One-Shot: Item 47", 2012, "tt2247732", "special", "Phase One · Infinity Saga", chrono = 12),
            // Phase Two
            m("Iron Man 3", 2013, "tt1300854", group = "Phase Two · Infinity Saga", chrono = 14),
            m("Marvel One-Shot: Agent Carter", 2013, "tt3067038", "special", "Phase Two · Infinity Saga", chrono = 3),
            m("Thor: The Dark World", 2013, "tt1981115", group = "Phase Two · Infinity Saga", chrono = 13),
            m("Captain America: The Winter Soldier", 2014, "tt1843866", group = "Phase Two · Infinity Saga", chrono = 16),
            m("Marvel One-Shot: All Hail the King", 2014, "tt3438640", "special", "Phase Two · Infinity Saga", chrono = 15),
            m("Guardians of the Galaxy", 2014, "tt2015381", group = "Phase Two · Infinity Saga", chrono = 17),
            m("Avengers: Age of Ultron", 2015, "tt2395427", group = "Phase Two · Infinity Saga", chrono = 23),
            m("Ant-Man", 2015, "tt0478970", group = "Phase Two · Infinity Saga", chrono = 24),
            // Phase Three
            m("Captain America: Civil War", 2016, "tt3498820", group = "Phase Three · Infinity Saga", chrono = 29),
            m("Doctor Strange", 2016, "tt1211837", group = "Phase Three · Infinity Saga", chrono = 34),
            m("Guardians of the Galaxy Vol. 2", 2017, "tt3896198", group = "Phase Three · Infinity Saga", chrono = 18),
            m("Spider-Man: Homecoming", 2017, "tt2250912", group = "Phase Three · Infinity Saga", chrono = 32),
            m("Thor: Ragnarok", 2017, "tt3501632", group = "Phase Three · Infinity Saga", chrono = 39),
            m("Black Panther", 2018, "tt1825683", group = "Phase Three · Infinity Saga", chrono = 31),
            m("Avengers: Infinity War", 2018, "tt4154756", group = "Phase Three · Infinity Saga", chrono = 43),
            m("Ant-Man and the Wasp", 2018, "tt5095030", group = "Phase Three · Infinity Saga", chrono = 42),
            m("Captain Marvel", 2019, "tt4154664", group = "Phase Three · Infinity Saga", chrono = 4),
            m("Avengers: Endgame", 2019, "tt4154796", group = "Phase Three · Infinity Saga", chrono = 44),
            m("Spider-Man: Far From Home", 2019, "tt6320628", group = "Phase Three · Infinity Saga", chrono = 51),
            // Phase Four
            m("WandaVision", 2021, "tt9140560", "show", "Phase Four · Multiverse Saga", chrono = 48),
            m("The Falcon and the Winter Soldier", 2021, "tt9208876", "show", "Phase Four · Multiverse Saga", chrono = 50),
            m("Loki", 2021, "tt9140554", "show", "Phase Four · Multiverse Saga", chrono = 45),
            m("Black Widow", 2021, "tt3480822", group = "Phase Four · Multiverse Saga", chrono = 30),
            m("What If...?", 2021, "tt10168312", "show", "Phase Four · Multiverse Saga", chrono = 46),
            m("Shang-Chi and the Legend of the Ten Rings", 2021, "tt9376612", group = "Phase Four · Multiverse Saga", chrono = 49),
            m("Eternals", 2021, "tt9032400", group = "Phase Four · Multiverse Saga", chrono = 52),
            m("Hawkeye", 2021, "tt10160804", "show", "Phase Four · Multiverse Saga", chrono = 55),
            m("Spider-Man: No Way Home", 2021, "tt10872600", group = "Phase Four · Multiverse Saga", chrono = 53),
            m("Moon Knight", 2022, "tt10234724", "show", "Phase Four · Multiverse Saga", chrono = 56),
            m("Doctor Strange in the Multiverse of Madness", 2022, "tt9419884", group = "Phase Four · Multiverse Saga", chrono = 54),
            m("Ms. Marvel", 2022, "tt10857164", "show", "Phase Four · Multiverse Saga", chrono = 60),
            m("Thor: Love and Thunder", 2022, "tt10648342", group = "Phase Four · Multiverse Saga", chrono = 61),
            m("I Am Groot", 2022, null, "show", "Phase Four · Multiverse Saga", chrono = 19),
            m("She-Hulk: Attorney at Law", 2022, "tt10857160", "show", "Phase Four · Multiverse Saga", chrono = 59),
            m("Werewolf by Night", 2022, "tt15318872", "special", "Phase Four · Multiverse Saga", chrono = 63),
            m("Black Panther: Wakanda Forever", 2022, "tt9114286", group = "Phase Four · Multiverse Saga", chrono = 57),
            m("The Guardians of the Galaxy Holiday Special", 2022, "tt13623136", "special", "Phase Four · Multiverse Saga", chrono = 64),
            // Phase Five
            m("Ant-Man and the Wasp: Quantumania", 2023, "tt10954600", group = "Phase Five · Multiverse Saga", chrono = 65),
            m("Guardians of the Galaxy Vol. 3", 2023, "tt6791350", group = "Phase Five · Multiverse Saga", chrono = 66),
            m("Secret Invasion", 2023, "tt13157618", "show", "Phase Five · Multiverse Saga", chrono = 67),
            m("Loki: Season 2", 2023, "tt9140554", "show", "Phase Five · Multiverse Saga", chrono = 69),
            m("The Marvels", 2023, "tt10676048", group = "Phase Five · Multiverse Saga", chrono = 68),
            m("Echo", 2024, "tt13966962", "show", "Phase Five · Multiverse Saga", chrono = 58),
            m("X-Men '97", 2024, null, "show", "Phase Five · Multiverse Saga"),
            m("Deadpool & Wolverine", 2024, "tt6263850", group = "Phase Five · Multiverse Saga", chrono = 71),
            m("Agatha All Along", 2024, "tt15571732", "show", "Phase Five · Multiverse Saga", chrono = 72),
            m("Your Friendly Neighborhood Spider-Man", 2025, null, "show", "Phase Five · Multiverse Saga"),
            m("Captain America: Brave New World", 2025, "tt14513804", group = "Phase Five · Multiverse Saga", chrono = 75),
            m("Daredevil: Born Again", 2025, "tt18923754", "show", "Phase Five · Multiverse Saga", chrono = 74),
            m("Thunderbolts*", 2025, "tt20969586", group = "Phase Five · Multiverse Saga", chrono = 76),
            m("Ironheart", 2025, "tt13623126", "show", "Phase Five · Multiverse Saga", chrono = 62),
            // Phase Six
            m("The Fantastic Four: First Steps", 2025, "tt10676052", group = "Phase Six · Multiverse Saga", chrono = 77),
            m("Eyes of Wakanda", 2025, null, "show", "Phase Six · Multiverse Saga", chrono = 1),
            m("Marvel Zombies", 2025, null, "show", "Phase Six · Multiverse Saga", chrono = 47),
            m("Wonder Man", 2026, "tt21066182", "show", "Phase Six · Multiverse Saga", chrono = 78),
            m("Daredevil: Born Again: Season 2", 2026, "tt18923754", "show", "Phase Six · Multiverse Saga", chrono = 79),
            m("The Punisher: One Last Kill", 2026, null, "special", "Phase Six · Multiverse Saga", chrono = 80),
            m("Spider-Man: Brand New Day", 2026, "tt22084616", group = "Phase Six · Multiverse Saga", chrono = 82),
            m("VisionQuest", 2026, "tt23112594", "show", "Phase Six · Multiverse Saga", chrono = 81),
            m("Avengers: Doomsday", 2026, "tt21357150", group = "Phase Six · Multiverse Saga", chrono = 83),
            m("Avengers: Secret Wars", 2027, null, group = "Phase Six · Multiverse Saga",
                chrono = 84, note = "Upcoming · 17 Dec 2027"),
            // Netflix Defenders — canon in Marvel's published timeline
            m("Daredevil", 2015, "tt3322312", "show", "Netflix Defenders", chrono = 21),
            m("Jessica Jones", 2015, "tt2357547", "show", "Netflix Defenders", chrono = 22),
            m("Luke Cage", 2016, "tt3322314", "show", "Netflix Defenders", chrono = 26),
            m("Iron Fist", 2017, "tt3322316", "show", "Netflix Defenders", chrono = 27),
            m("The Defenders", 2017, "tt4230076", "show", "Netflix Defenders", chrono = 28),
            m("The Punisher", 2017, "tt5675620", "show", "Netflix Defenders", chrono = 33),
            // Legacy Marvel TV — adjacent, not in Marvel's timeline order
            m("Agents of S.H.I.E.L.D.", 2013, "tt2364582", "show", "Marvel Television (legacy)"),
            m("Agent Carter", 2015, "tt3475734", "show", "Marvel Television (legacy)"),
            m("Inhumans", 2017, "tt4154858", "show", "Marvel Television (legacy)"),
            m("Runaways", 2017, null, "show", "Marvel Television (legacy)"),
            m("Cloak & Dagger", 2018, null, "show", "Marvel Television (legacy)"),
        ),
    )

    // -----------------------------------------------------------------
    // DC — split by universe. A project shows ONLY its own universe.
    // -----------------------------------------------------------------
    private val dceu = universe(
        "dceu", "DC Extended Universe", "DCEU · 2013–2023",
        listOf(
            m("Man of Steel", 2013, "tt0770828", group = "DCEU films", chrono = 3),
            m("Batman v Superman: Dawn of Justice", 2016, "tt2975590", group = "DCEU films", chrono = 4),
            m("Suicide Squad", 2016, "tt1386697", group = "DCEU films", chrono = 5),
            m("Wonder Woman", 2017, "tt0451279", group = "DCEU films", chrono = 1),
            m("Justice League", 2017, "tt0974015", group = "DCEU films", chrono = 6),
            m("Aquaman", 2018, "tt1477834", group = "DCEU films", chrono = 7),
            m("Shazam!", 2019, "tt0448115", group = "DCEU films", chrono = 8),
            m("Birds of Prey", 2020, "tt7713068", group = "DCEU films", chrono = 9),
            m("Wonder Woman 1984", 2020, "tt7126948", group = "DCEU films", chrono = 2),
            m("Zack Snyder's Justice League", 2021, "tt12361974", group = "Alternate cut", chrono = 6,
                note = "Alternate cut of Justice League"),
            m("The Suicide Squad", 2021, "tt6334354", group = "DCEU films", chrono = 10),
            m("Peacemaker: Season 1", 2022, "tt13146488", "show", "DCEU series", chrono = 11),
            m("Black Adam", 2022, "tt6443346", group = "DCEU films", chrono = 12),
            m("Shazam! Fury of the Gods", 2023, "tt10151854", group = "DCEU films", chrono = 13),
            m("The Flash", 2023, "tt0439572", group = "DCEU films", chrono = 14),
            m("Blue Beetle", 2023, "tt9362930", group = "DCEU films", chrono = 15),
            m("Aquaman and the Lost Kingdom", 2023, "tt9663764", group = "DCEU films", chrono = 16),
        ),
    )

    private val dcu = universe(
        "dcu", "DC Universe", "DCU · Chapter One: Gods and Monsters",
        listOf(
            m("Creature Commandos", 2024, null, "show", "Chapter One: Gods and Monsters"),
            m("Superman", 2025, "tt5950044", group = "Chapter One: Gods and Monsters"),
            m("Peacemaker: Season 2", 2025, "tt13146488", "show", "Chapter One: Gods and Monsters"),
            m("Supergirl", 2026, null, group = "Chapter One: Gods and Monsters"),
            m("Lanterns", 2026, null, "show", "Chapter One: Gods and Monsters"),
            m("Clayface", 2026, null, group = "Chapter One: Gods and Monsters"),
            m("Man of Tomorrow", 2027, null, group = "Chapter One: Gods and Monsters",
                note = "Upcoming · 9 Jul 2027"),
        ),
    )

    private val reevesBatman = universe(
        "reeves-batman", "The Batman Universe",
        "Elseworlds · Matt Reeves' Epic Crime Saga",
        listOf(
            m("The Batman", 2022, "tt1877830", group = "Epic Crime Saga"),
            m("The Penguin", 2024, "tt15435876", "show", "Epic Crime Saga"),
            m("The Batman: Part II", 2028, null, group = "Epic Crime Saga",
                note = "Upcoming · 2028"),
        ),
    )

    private val joker = universe(
        "joker", "Joker Universe", "Elseworlds · Todd Phillips",
        listOf(
            m("Joker", 2019, "tt7286456", group = "Joker films"),
            m("Joker: Folie à Deux", 2024, "tt11315808", group = "Joker films"),
        ),
    )

    private val nolanBatman = universe(
        "nolan-batman", "The Dark Knight Trilogy", "Christopher Nolan",
        listOf(
            m("Batman Begins", 2005, "tt0372784", group = "Dark Knight trilogy"),
            m("The Dark Knight", 2008, "tt0468569", group = "Dark Knight trilogy"),
            m("The Dark Knight Rises", 2012, "tt1345836", group = "Dark Knight trilogy"),
        ),
    )

    private val burtonBatman = universe(
        "burton-batman", "Batman (1989–1997)", "Burton / Schumacher era",
        listOf(
            m("Batman", 1989, "tt0096895", group = "Burton / Schumacher"),
            m("Batman Returns", 1992, "tt0103776", group = "Burton / Schumacher"),
            m("Batman Forever", 1995, "tt0112462", group = "Burton / Schumacher"),
            m("Batman & Robin", 1997, "tt0118688", group = "Burton / Schumacher"),
        ),
    )

    private val arrowverse = universe(
        "arrowverse", "Arrowverse", "The CW DC universe",
        listOf(
            m("Arrow", 2012, "tt2193021", "show", "Arrowverse series"),
            m("The Flash", 2014, "tt3107288", "show", "Arrowverse series"),
            m("Constantine", 2014, "tt3489184", "show", "Arrowverse series"),
            m("Supergirl", 2015, "tt4016454", "show", "Arrowverse series"),
            m("DC's Legends of Tomorrow", 2016, "tt4532368", "show", "Arrowverse series"),
            m("Black Lightning", 2018, "tt6045840", "show", "Arrowverse series"),
            m("Batwoman", 2019, "tt8712204", "show", "Arrowverse series"),
        ),
    )

    private val dcau = universe(
        "dcau", "DC Animated Universe", "Timmverse",
        listOf(
            m("Batman: The Animated Series", 1992, "tt0103359", "show", "DCAU"),
            m("Batman: Mask of the Phantasm", 1993, "tt0112467", group = "DCAU"),
            m("Superman: The Animated Series", 1996, "tt0115377", "show", "DCAU"),
            m("Batman Beyond", 1999, "tt0147746", "show", "DCAU"),
            m("Static Shock", 2000, "tt0247186", "show", "DCAU"),
            m("Justice League", 2001, "tt0275137", "show", "DCAU"),
            m("Justice League Unlimited", 2004, "tt0516494", "show", "DCAU"),
        ),
    )

    // More curated franchises are appended in UniversesMore.kt.
    internal val core: List<FranchiseRail> = listOf(
        mcu, dceu, dcu, reevesBatman, joker, nolanBatman, burtonBatman,
        arrowverse, dcau,
    )

    val all: List<FranchiseRail> get() = core + UniversesMore.all

    private fun norm(title: String): String = title.lowercase()
        .replace("&", "and").replace(Regex("[^a-z0-9]+"), " ").trim()
        .removePrefix("the ")

    /**
     * The curated universe this project belongs to — and only that one.
     * Match by IMDb id first, then exact title (+year when both known,
     * so e.g. Superman 2025 lands in DCU, never DCEU).
     */
    fun curatedFor(item: MediaItem): FranchiseRail? {
        val imdb = item.imdb?.takeIf { it.startsWith("tt") }
        if (imdb != null) {
            // Peacemaker S1/S2 share one IMDb id across DCEU/DCU: the
            // show as a whole maps to DCU (its current home); season
            // entries inside each universe stay labelled.
            val matches = all.filter { rail ->
                rail.members.any { it.imdb == imdb }
            }
            if (matches.size == 1) return matches.first()
            if (matches.size > 1) {
                // Prefer the universe whose member title matches exactly,
                // else the later/current universe (DCU over DCEU).
                matches.firstOrNull { rail ->
                    rail.members.any {
                        it.imdb == imdb && norm(it.title) == norm(item.title)
                    }
                }?.let { return it }
                return matches.last()
            }
        }
        val title = norm(item.title)
        if (title.isBlank()) return null
        return all.firstOrNull { rail ->
            rail.members.any { member ->
                norm(member.title) == title &&
                    (item.year == null || member.year == null ||
                        member.year == item.year)
            }
        }
    }
}
