# Fleet rebalance plan

Status: implemented in source and verified with a build. The game has not been launched to playtest it.

The first fleet is due after 10 minutes, with five minutes between successful fleets. One random eligible player in the Overworld or Nether is targeted per wave. The End has no fleet waves. A bomber-only wave contains no zombie or skeleton; open-sky roaming raiders retain the latest regular fleet's tier mix during that wave.

| Wave | Approximate time | Regular raiders | Bombers |
| --- | --- | --- | --- |
| 1 | 0:10 | 2 level 1 | — |
| 2 | 0:15 | 3 level 1 | — |
| 3 | 0:20 | 2 level 1, 1 level 2 | — |
| 4 | 0:25 | 2 level 1, 1 level 2 | 1 level 1 |
| 5 | 0:30 | 3 level 2 | — |
| 6 | 0:35 | — | 3 level 1 |
| 7 | 0:40 | 1 level 2, 2 level 3 | 1 level 1 |
| 8 | 0:45 | 1 level 2, 3 level 3 | — |
| 9 | 0:50 | 4 level 3 | — |
| 10 | 0:55 | 5 level 3 | 1 level 2 |
| 11 | 1:00 | 5 level 3 | — |
| 12 | 1:05 | — | 3 level 1, 2 level 2 |
| 13 | 1:10 | 4 level 3, 1 level 2 | 1 level 1 |
| 14 | 1:15 | 5 level 3 | — |
| 15 | 1:20 | 4 level 3, 1 level 2 | — |

Wave 12 is a one-time bomber-only raid. From wave 16 onward, repeat this five-wave cycle:

| Cycle position | Example wave | Regular raiders | Bombers |
| --- | --- | --- | --- |
| 1 | 16 | 5 level 3 | 1 level 2 |
| 2 | 17 | 5 level 3 | — |
| 3 | 18 | 4 level 3, 1 level 2 | 1 level 1 |
| 4 | 19 | 5 level 3 | — |
| 5 | 20 | 4 level 3, 1 level 2 | — |

Level 2 regular raiders first arrive in wave 3 at about 0:20; level 2 open-sky roamers can appear after that wave. Level 3 regular raiders first arrive in wave 7 at about 0:40; level 3 open-sky roamers can appear after that wave. The five-bomber raid at wave 12 does not change the roaming tier mix.

## Level 3 skeleton direction

Currently carries an unenchanted bow, diamond helmet and boots, iron leggings, and a one-use Void Totem. Its bow goal fires every 6 ticks (up to about 3.3 shots per second when in range with line of sight).

Keep the fast six-tick spacing within a burst: fire three arrows at ticks 0, 6, and 12. Then wait 40 ticks after the third shot before starting another burst, matching the level 1 skeleton's current bow interval. Keep the bow unenchanted unless a later decision changes that. Implemented in the level 3 bow attack goal; playtesting can still tune the reload interval.
