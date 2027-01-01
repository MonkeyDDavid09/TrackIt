/* Sample catalog for TrackIt. Each show has seasons with a start date and
   episode count. Episode dates are one week apart from the season start. */
const CATALOG = [
  // ---- TV shows ----
  {
    id: 'breaking-bad', type: 'show', title: 'Breaking Bad', year: 2008,
    genres: ['Drama', 'Crime'], color: '#2f5d50', icon: '⚗️',
    overview: 'A chemistry teacher turns to crime after a bad diagnosis.',
    seasons: [
      { n: 1, eps: 7, start: '2008-01-20' },
      { n: 2, eps: 13, start: '2009-03-08' },
      { n: 3, eps: 13, start: '2010-03-21' },
      { n: 4, eps: 13, start: '2011-07-17' },
      { n: 5, eps: 16, start: '2012-07-15' }
    ]
  },
  {
    id: 'stranger-things', type: 'show', title: 'Stranger Things', year: 2016,
    genres: ['Sci-Fi', 'Horror', 'Drama'], color: '#7a1f2b', icon: '🔦',
    overview: 'A boy goes missing and a strange girl shows up.',
    seasons: [
      { n: 1, eps: 8, start: '2016-07-15' },
      { n: 2, eps: 9, start: '2017-10-27' },
      { n: 3, eps: 8, start: '2019-07-04' },
      { n: 4, eps: 9, start: '2022-05-27' },
      { n: 5, eps: 8, start: '2025-11-26' }
    ]
  },
  {
    id: 'the-last-of-us', type: 'show', title: 'The Last of Us', year: 2023,
    genres: ['Drama', 'Sci-Fi'], color: '#3c4a2f', icon: '🌿',
    overview: 'Two survivors cross a broken country together.',
    seasons: [
      { n: 1, eps: 9, start: '2023-01-15' },
      { n: 2, eps: 7, start: '2025-04-20' }
    ]
  },
  {
    id: 'severance', type: 'show', title: 'Severance', year: 2022,
    genres: ['Sci-Fi', 'Mystery'], color: '#1f4b6e', icon: '🪪',
    overview: 'Workers split their memories between work and home.',
    seasons: [
      { n: 1, eps: 9, start: '2022-02-18' },
      { n: 2, eps: 10, start: '2025-01-17' }
    ]
  },
  {
    id: 'the-bear', type: 'show', title: 'The Bear', year: 2022,
    genres: ['Drama', 'Comedy'], color: '#8a3b1c', icon: '🍳',
    overview: 'A chef runs his late brother\'s sandwich shop.',
    seasons: [
      { n: 1, eps: 8, start: '2022-06-23' },
      { n: 2, eps: 10, start: '2023-06-22' },
      { n: 3, eps: 10, start: '2024-06-27' },
      { n: 4, eps: 10, start: '2025-06-25' }
    ]
  },
  {
    id: 'house-of-the-dragon', type: 'show', title: 'House of the Dragon', year: 2022,
    genres: ['Fantasy', 'Drama'], color: '#5a1e1e', icon: '🐉',
    overview: 'A royal family fights over the throne.',
    seasons: [
      { n: 1, eps: 10, start: '2022-08-21' },
      { n: 2, eps: 8, start: '2024-06-16' },
      { n: 3, eps: 8, start: '2027-01-11' }
    ]
  },
  {
    id: 'the-white-lotus', type: 'show', title: 'The White Lotus', year: 2021,
    genres: ['Comedy', 'Drama'], color: '#2c6e6a', icon: '🌺',
    overview: 'Guests and staff at a resort, one week at a time.',
    seasons: [
      { n: 1, eps: 6, start: '2021-07-11' },
      { n: 2, eps: 7, start: '2022-10-30' },
      { n: 3, eps: 8, start: '2025-02-16' }
    ]
  },
  {
    id: 'fallout', type: 'show', title: 'Fallout', year: 2024,
    genres: ['Sci-Fi', 'Action'], color: '#6b5a1e', icon: '☢️',
    overview: 'A vault dweller walks out into a ruined world.',
    seasons: [
      { n: 1, eps: 8, start: '2024-04-10' },
      { n: 2, eps: 8, start: '2027-01-22' }
    ]
  },
  {
    id: 'andor', type: 'show', title: 'Andor', year: 2022,
    genres: ['Sci-Fi', 'Drama'], color: '#3a3a4a', icon: '🚀',
    overview: 'How a thief became a rebel leader.',
    seasons: [
      { n: 1, eps: 12, start: '2022-09-21' },
      { n: 2, eps: 12, start: '2025-04-22' }
    ]
  },
  {
    id: 'the-office-us', type: 'show', title: 'The Office (US)', year: 2005,
    genres: ['Comedy'], color: '#4a5a6b', icon: '📎',
    overview: 'A mockumentary about a paper company office.',
    seasons: [
      { n: 1, eps: 6, start: '2005-03-24' },
      { n: 2, eps: 22, start: '2005-09-20' },
      { n: 3, eps: 25, start: '2006-09-21' },
      { n: 4, eps: 19, start: '2007-09-27' },
      { n: 5, eps: 28, start: '2008-09-25' },
      { n: 6, eps: 26, start: '2009-09-17' }
    ]
  },

  // ---- Anime ----
  {
    id: 'frieren', type: 'anime', title: 'Frieren: Beyond Journey\'s End', year: 2023,
    genres: ['Fantasy', 'Adventure'], color: '#3a4a7a', icon: '🪄',
    overview: 'An elf mage walks the old road after the party ends.',
    seasons: [
      { n: 1, eps: 28, start: '2023-09-29' },
      { n: 2, eps: 10, start: '2027-01-15' }
    ]
  },
  {
    id: 'attack-on-titan', type: 'anime', title: 'Attack on Titan', year: 2013,
    genres: ['Action', 'Drama'], color: '#4a3a2a', icon: '⚔️',
    overview: 'People live behind walls that keep out giants.',
    seasons: [
      { n: 1, eps: 25, start: '2013-04-07' },
      { n: 2, eps: 12, start: '2017-04-01' },
      { n: 3, eps: 22, start: '2018-07-23' },
      { n: 4, eps: 28, start: '2020-12-07' }
    ]
  },
  {
    id: 'jujutsu-kaisen', type: 'anime', title: 'Jujutsu Kaisen', year: 2020,
    genres: ['Action', 'Fantasy'], color: '#5a2a6b', icon: '👁️',
    overview: 'A student joins a school that fights curses.',
    seasons: [
      { n: 1, eps: 24, start: '2020-10-03' },
      { n: 2, eps: 23, start: '2023-07-06' },
      { n: 3, eps: 24, start: '2027-01-09' }
    ]
  },
  {
    id: 'one-piece', type: 'anime', title: 'One Piece', year: 1999,
    genres: ['Adventure', 'Action'], color: '#7a4a1e', icon: '🏴‍☠️',
    overview: 'A young pirate looks for the greatest treasure.',
    seasons: [
      { n: 1, eps: 20, start: '1999-10-20' }
    ]
  },

  // ---- Movies ----
  { id: 'inception', type: 'movie', title: 'Inception', year: 2010, genres: ['Sci-Fi', 'Action'], color: '#2a3a4a', icon: '🌆', runtime: 148, release: '2010-07-16', overview: 'A thief steals ideas from dreams.' },
  { id: 'interstellar', type: 'movie', title: 'Interstellar', year: 2014, genres: ['Sci-Fi', 'Drama'], color: '#2a2a3a', icon: '🪐', runtime: 169, release: '2014-11-07', overview: 'A crew travels through a wormhole to save Earth.' },
  { id: 'the-dark-knight', type: 'movie', title: 'The Dark Knight', year: 2008, genres: ['Action', 'Crime'], color: '#1e1e26', icon: '🦇', runtime: 152, release: '2008-07-18', overview: 'Batman faces a criminal who wants chaos.' },
  { id: 'dune-part-two', type: 'movie', title: 'Dune: Part Two', year: 2024, genres: ['Sci-Fi', 'Adventure'], color: '#7a5a2a', icon: '🏜️', runtime: 166, release: '2024-03-01', overview: 'A young duke joins the desert people.' },
  { id: 'oppenheimer', type: 'movie', title: 'Oppenheimer', year: 2023, genres: ['Drama', 'History'], color: '#3a2a2a', icon: '💥', runtime: 180, release: '2023-07-21', overview: 'The story of the man behind the bomb.' },
  { id: 'eeaao', type: 'movie', title: 'Everything Everywhere All at Once', year: 2022, genres: ['Sci-Fi', 'Comedy'], color: '#6b2a5a', icon: '🥯', runtime: 139, release: '2022-03-25', overview: 'A woman must save the world across many lives.' },
  { id: 'parasite', type: 'movie', title: 'Parasite', year: 2019, genres: ['Thriller', 'Drama'], color: '#2a4a3a', icon: '🏠', runtime: 132, release: '2019-05-30', overview: 'A poor family gets close to a rich one.' },
  { id: 'spirited-away', type: 'movie', title: 'Spirited Away', year: 2001, genres: ['Animation', 'Fantasy'], color: '#2a5a6b', icon: '🐉', runtime: 125, release: '2001-07-20', overview: 'A girl finds a world of spirits.' },
  { id: 'the-godfather', type: 'movie', title: 'The Godfather', year: 1972, genres: ['Crime', 'Drama'], color: '#2a2622', icon: '🕴️', runtime: 175, release: '1972-03-24', overview: 'The aging leader of a crime family steps back.' },
  { id: 'pulp-fiction', type: 'movie', title: 'Pulp Fiction', year: 1994, genres: ['Crime', 'Drama'], color: '#4a3a2a', icon: '🍔', runtime: 154, release: '1994-10-14', overview: 'Several crime stories cross each other.' },
  { id: 'dune-part-three', type: 'movie', title: 'Dune: Part Three', year: 2027, genres: ['Sci-Fi', 'Adventure'], color: '#8a6a2a', icon: '🐛', runtime: 150, release: '2027-06-18', overview: 'The last part of the desert saga.' },
  { id: 'the-batman-part-two', type: 'movie', title: 'The Batman Part II', year: 2027, genres: ['Action', 'Crime'], color: '#1a1a22', icon: '🦇', runtime: 150, release: '2027-10-01', overview: 'The next chapter for the detective in the cape.' },
  { id: 'avengers-secret-wars', type: 'movie', title: 'Avengers: Secret Wars', year: 2027, genres: ['Action', 'Sci-Fi'], color: '#3a1a2a', icon: '🛡️', runtime: 160, release: '2027-12-17', overview: 'The heroes meet on a new battle world.' }
];
