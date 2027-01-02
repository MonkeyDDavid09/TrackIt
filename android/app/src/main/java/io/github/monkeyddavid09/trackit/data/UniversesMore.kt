package io.github.monkeyddavid09.trackit.data

/**
 * More curated franchises (alpha13) — researched 2027-01-02.
 * Accuracy over coverage: verified members only, release order is
 * list order, chronological order only where well-defined.
 * Upcoming titles labelled. Parallel retellings (Drishyam Malayalam
 * vs Hindi) grouped, never interleaved. Some IMDb ids from research
 * were unverified candidates; title+year matching backs them up.
 */
object UniversesMore {

    private fun m(
        title: String, year: Int, imdb: String? = null,
        type: String = "movie", group: String = "",
        chrono: Int? = null, note: String? = null,
    ) = FranchiseMember(
        qid = imdb ?: "curated:" + title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-"),
        title = title, year = year, imdb = imdb, type = type,
        group = group, chronoOrder = chrono, note = note,
    )

    private fun universe(
        id: String, name: String, subtitle: String,
        members: List<FranchiseMember>,
    ): FranchiseRail = FranchiseRail(
        name = name,
        members = members.mapIndexed { i, member ->
            member.copy(releaseOrder = i + 1, qid = member.qid + "#" + (i + 1))
        },
        id = id, subtitle = subtitle, source = "Curated universe list",
    )

    private val xmen = universe(
        "xmen", "X-Men Universe", "Fox X-Men films",
        listOf(
            m("X-Men", 2000, "tt0120903", group = "Original trilogy", chrono = 6),
            m("X2: X-Men United", 2003, "tt0290334", group = "Original trilogy", chrono = 7),
            m("X-Men: The Last Stand", 2006, "tt0376994", group = "Original trilogy", chrono = 8),
            m("X-Men Origins: Wolverine", 2009, "tt0458525", group = "Wolverine", chrono = 3),
            m("X-Men: First Class", 2011, "tt1270798", group = "Prequel films", chrono = 1),
            m("The Wolverine", 2013, "tt1430132", group = "Wolverine", chrono = 9),
            m("X-Men: Days of Future Past", 2014, "tt1877832", group = "Prequel films", chrono = 2),
            m("Deadpool", 2016, "tt1431045", group = "Deadpool", chrono = 10),
            m("X-Men: Apocalypse", 2016, "tt3385516", group = "Prequel films", chrono = 4),
            m("Logan", 2017, "tt3315342", group = "Wolverine", chrono = 13),
            m("Deadpool 2", 2018, "tt5463162", group = "Deadpool", chrono = 11),
            m("Dark Phoenix", 2019, "tt6565702", group = "Prequel films", chrono = 5),
            m("The New Mutants", 2020, "tt4682266", group = "Spin-off", chrono = 12),
        ),
    )

    private val spiderVerse = universe(
        "spiderVerse", "Spider-Verse", "Animated Spider-Verse trilogy",
        listOf(
            m("Spider-Man: Into the Spider-Verse", 2018, "tt4633694", group = "Spider-Verse trilogy"),
            m("Spider-Man: Across the Spider-Verse", 2023, "tt9362722", group = "Spider-Verse trilogy"),
            m("Spider-Man: Beyond the Spider-Verse", 2027, null, group = "Spider-Verse trilogy", note = "Upcoming"),
        ),
    )

    private val starWars = universe(
        "starWars", "Star Wars", "Skywalker saga · anthology · series",
        listOf(
            m("Star Wars: Episode IV - A New Hope", 1977, "tt0076759", group = "Original trilogy", chrono = 16),
            m("Star Wars: Episode V - The Empire Strikes Back", 1980, "tt0080684", group = "Original trilogy", chrono = 17),
            m("Star Wars: Episode VI - Return of the Jedi", 1983, "tt0086190", group = "Original trilogy", chrono = 18),
            m("Star Wars: Episode I - The Phantom Menace", 1999, "tt0120915", group = "Prequel trilogy", chrono = 2),
            m("Star Wars: Episode II - Attack of the Clones", 2002, "tt0121765", group = "Prequel trilogy", chrono = 3),
            m("Star Wars: Episode III - Revenge of the Sith", 2005, "tt0121766", group = "Prequel trilogy", chrono = 6),
            m("Star Wars: The Clone Wars", 2008, "tt1185834", group = "Anthology films", chrono = 4),
            m("Star Wars: The Clone Wars", 2008, "tt0458290", "show", group = "Animated series", chrono = 5),
            m("Star Wars Rebels", 2014, "tt2930604", "show", group = "Animated series", chrono = 13),
            m("Star Wars: Episode VII - The Force Awakens", 2015, "tt2488496", group = "Sequel trilogy", chrono = 26),
            m("Rogue One: A Star Wars Story", 2016, "tt3748528", group = "Anthology films", chrono = 15),
            m("Star Wars: Episode VIII - The Last Jedi", 2017, "tt2527336", group = "Sequel trilogy", chrono = 27),
            m("Solo: A Star Wars Story", 2018, "tt3778644", group = "Anthology films", chrono = 8),
            m("Star Wars Resistance", 2018, "tt8076036", "show", group = "Animated series", chrono = 25),
            m("The Mandalorian", 2019, "tt8111088", "show", group = "Live-action series", chrono = 19),
            m("Star Wars: Episode IX - The Rise of Skywalker", 2019, "tt2527338", group = "Sequel trilogy", chrono = 28),
            m("Star Wars: The Bad Batch", 2021, "tt12887608", "show", group = "Animated series", chrono = 7),
            m("The Book of Boba Fett", 2021, "tt13668894", "show", group = "Live-action series", chrono = 20),
            m("Obi-Wan Kenobi", 2022, "tt8466564", "show", group = "Live-action series", chrono = 9),
            m("Andor", 2022, "tt9253284", "show", group = "Live-action series", chrono = 14),
            m("Star Wars: Tales of the Jedi", 2022, "tt13674624", "show", group = "Animated series"),
            m("Ahsoka", 2023, "tt13622776", "show", group = "Live-action series", chrono = 21),
            m("Star Wars: The Acolyte", 2024, "tt12262202", "show", group = "Live-action series", chrono = 1),
            m("Skeleton Crew", 2024, "tt20600980", "show", group = "Live-action series", chrono = 22),
            m("Star Wars: Tales of the Empire", 2024, "tt25427136", "show", group = "Animated series"),
            m("Star Wars: Tales of the Underworld", 2025, null, "show", group = "Animated series"),
            m("The Mandalorian and Grogu", 2026, null, group = "Anthology films", chrono = 23),
            m("Star Wars: Maul - Shadow Lord", 2026, null, "show", group = "Animated series"),
            m("Star Wars: Starfighter", 2027, null, group = "Anthology films", note = "Upcoming · May 2027"),
        ),
    )

    private val wizarding = universe(
        "wizarding", "Wizarding World", "Harry Potter · Fantastic Beasts",
        listOf(
            m("Harry Potter and the Philosopher's Stone", 2001, "tt0241527", group = "Harry Potter", chrono = 4),
            m("Harry Potter and the Chamber of Secrets", 2002, "tt0295297", group = "Harry Potter", chrono = 5),
            m("Harry Potter and the Prisoner of Azkaban", 2004, "tt0304141", group = "Harry Potter", chrono = 6),
            m("Harry Potter and the Goblet of Fire", 2005, "tt0330373", group = "Harry Potter", chrono = 7),
            m("Harry Potter and the Order of the Phoenix", 2007, "tt0373889", group = "Harry Potter", chrono = 8),
            m("Harry Potter and the Half-Blood Prince", 2009, "tt0417741", group = "Harry Potter", chrono = 9),
            m("Harry Potter and the Deathly Hallows: Part 1", 2010, "tt0926084", group = "Harry Potter", chrono = 10),
            m("Harry Potter and the Deathly Hallows: Part 2", 2011, "tt1201607", group = "Harry Potter", chrono = 11),
            m("Fantastic Beasts and Where to Find Them", 2016, "tt3183660", group = "Fantastic Beasts", chrono = 1),
            m("Fantastic Beasts: The Crimes of Grindelwald", 2018, "tt4123430", group = "Fantastic Beasts", chrono = 2),
            m("Fantastic Beasts: The Secrets of Dumbledore", 2022, "tt4123432", group = "Fantastic Beasts", chrono = 3),
        ),
    )

    private val middleEarth = universe(
        "middleEarth", "Middle-earth", "The Lord of the Rings · The Hobbit",
        listOf(
            m("The Lord of the Rings: The Fellowship of the Ring", 2001, "tt0120737", group = "The Lord of the Rings", chrono = 6),
            m("The Lord of the Rings: The Two Towers", 2002, "tt0167261", group = "The Lord of the Rings", chrono = 7),
            m("The Lord of the Rings: The Return of the King", 2003, "tt0167260", group = "The Lord of the Rings", chrono = 8),
            m("The Hobbit: An Unexpected Journey", 2012, "tt0903624", group = "The Hobbit", chrono = 3),
            m("The Hobbit: The Desolation of Smaug", 2013, "tt1170358", group = "The Hobbit", chrono = 4),
            m("The Hobbit: The Battle of the Five Armies", 2014, "tt2310332", group = "The Hobbit", chrono = 5),
            m("The Lord of the Rings: The Rings of Power", 2022, "tt7631058", "show", group = "Amazon series", chrono = 1),
            m("The Lord of the Rings: The War of the Rohirrim", 2024, "tt14824600", group = "Standalone", chrono = 2),
            m("The Lord of the Rings: The Hunt for Gollum", 2027, null, group = "Standalone", note = "Upcoming · 17 Dec 2027"),
        ),
    )

    private val fast = universe(
        "fast", "Fast & Furious", "Main saga · spin-off",
        listOf(
            m("The Fast and the Furious", 2001, "tt0232500", group = "Main saga", chrono = 1),
            m("2 Fast 2 Furious", 2003, "tt0322259", group = "Main saga", chrono = 2),
            m("The Fast and the Furious: Tokyo Drift", 2006, "tt0463985", group = "Main saga", chrono = 7),
            m("Fast & Furious", 2009, "tt1013752", group = "Main saga", chrono = 3),
            m("Fast Five", 2011, "tt1596343", group = "Main saga", chrono = 4),
            m("Fast & Furious 6", 2013, "tt1905041", group = "Main saga", chrono = 5),
            m("Furious 7", 2015, "tt2820852", group = "Main saga", chrono = 8),
            m("The Fate of the Furious", 2017, "tt4630562", group = "Main saga", chrono = 9),
            m("Fast & Furious Presents: Hobbs & Shaw", 2019, "tt6806448", group = "Spin-off", chrono = 10),
            m("F9", 2021, "tt5433138", group = "Main saga", chrono = 11),
            m("Fast X", 2023, "tt5433140", group = "Main saga", chrono = 12),
        ),
    )

    private val johnWick = universe(
        "johnWick", "John Wick", "Main films · spin-offs",
        listOf(
            m("John Wick", 2014, "tt2911666", group = "Main films", chrono = 2),
            m("John Wick: Chapter 2", 2017, "tt4425200", group = "Main films", chrono = 3),
            m("John Wick: Chapter 3 - Parabellum", 2019, "tt6146586", group = "Main films", chrono = 4),
            m("John Wick: Chapter 4", 2023, "tt10366206", group = "Main films", chrono = 6),
            m("The Continental: From the World of John Wick", 2023, null, "show", group = "Prequel series", chrono = 1),
            m("Ballerina", 2025, "tt7181546", group = "Spin-off", chrono = 5),
        ),
    )

    private val monsterVerse = universe(
        "monsterVerse", "MonsterVerse", "Godzilla · Kong",
        listOf(
            m("Godzilla", 2014, "tt0831387", group = "MonsterVerse films", chrono = 3),
            m("Kong: Skull Island", 2017, "tt3731562", group = "MonsterVerse films", chrono = 1),
            m("Godzilla: King of the Monsters", 2019, "tt3741700", group = "MonsterVerse films", chrono = 5),
            m("Godzilla vs. Kong", 2021, "tt5034838", group = "MonsterVerse films", chrono = 6),
            m("Skull Island", 2023, null, "show", group = "Animated series", chrono = 2),
            m("Monarch: Legacy of Monsters", 2023, "tt17220216", "show", group = "Live-action series", chrono = 4),
            m("Godzilla x Kong: The New Empire", 2024, "tt14539740", group = "MonsterVerse films", chrono = 7),
            m("Godzilla x Kong: Supernova", 2027, null, group = "MonsterVerse films", note = "Upcoming · 26 Mar 2027"),
        ),
    )

    private val conjuring = universe(
        "conjuring", "The Conjuring Universe", "Conjuring · Annabelle · The Nun",
        listOf(
            m("The Conjuring", 2013, "tt1457767", group = "Main films", chrono = 5),
            m("Annabelle", 2014, "tt3322940", group = "Annabelle", chrono = 4),
            m("The Conjuring 2", 2016, "tt3065204", group = "Main films", chrono = 8),
            m("Annabelle: Creation", 2017, "tt5140878", group = "Annabelle", chrono = 2),
            m("The Nun", 2018, "tt5814060", group = "The Nun", chrono = 1),
            m("The Curse of La Llorona", 2019, "tt4913966", group = "Disputed", chrono = 7, note = "Shared character; not counted by producers"),
            m("Annabelle Comes Home", 2019, "tt8350360", group = "Annabelle", chrono = 6),
            m("The Conjuring: The Devil Made Me Do It", 2021, "tt7069210", group = "Main films", chrono = 9),
            m("The Nun II", 2023, "tt10160976", group = "The Nun", chrono = 3),
            m("The Conjuring: Last Rites", 2025, "tt22898462", group = "Main films", chrono = 10),
        ),
    )

    private val drishyam = universe(
        "drishyam", "Drishyam", "Malayalam originals · Hindi versions",
        listOf(
            m("Drishyam", 2013, "tt3417422", group = "Malayalam originals"),
            m("Drishyam 2", 2021, "tt12361178", group = "Malayalam originals"),
            m("Drishyam 3", 2026, null, group = "Malayalam originals"),
            m("Drishyam", 2015, "tt4430212", group = "Hindi versions"),
            m("Drishyam 2", 2022, "tt15501640", group = "Hindi versions"),
            m("Drishyam: The Conclusion", 2026, null, group = "Hindi versions"),
        ),
    )
    val all: List<FranchiseRail> = listOf(
        xmen, spiderVerse, starWars, wizarding, middleEarth,
        fast, johnWick, monsterVerse, conjuring, drishyam,
    )
}
