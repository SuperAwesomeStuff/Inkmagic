# Research: Game Design 101 (Game Maker's Toolkit)

**Status:** background, read through the [design-lens skill](../../.claude/skills/design-lens/SKILL.md), which cites these sections by number. Gathered November 2026 from the English captions of Mark Brown's 11-video [Game Design 101 playlist](https://www.youtube.com/playlist?list=PLc38fcMFcV_vToz9Nvc_YQTNH8hkIQ2uC). Quotes come from the captions. Developer stories are as GMTK tells them and weren't checked against the original interviews.

Videos: [1 Ten lessons](https://www.youtube.com/watch?v=Cm2_drGLGbc), [2 Playtesting](https://www.youtube.com/watch?v=9Yomqk0C6kE), [3 MDA and vision](https://www.youtube.com/watch?v=iIOIT3dCy5w), [4 Solving problems](https://www.youtube.com/watch?v=rJZyPdYIbZI), [5 Economies](https://www.youtube.com/watch?v=Zrf1cou_yVo), [7 Skill](https://www.youtube.com/watch?v=XSvclSkmdyY), [8 Follow the fun](https://www.youtube.com/watch?v=kMDe7_YwVKI), [9 Feedback loops](https://www.youtube.com/watch?v=H4kbJObhcHw), [10 Steering](https://www.youtube.com/watch?v=7L8vAGGitr8), [11 The Last Guardian](https://www.youtube.com/watch?v=Qot5_rMB8Jc). Video 6 is about careers.

## 1. Mechanics create the experience

The experience comes from the mechanics, not the plot, graphics or setting. Far Cry 2 and Far Cry 4 have nearly the same premise. Far Cry 4 gives lots of ammo and camps that stay cleared, and feels like a power fantasy. Far Cry 2's guns jam and its cars break down, and it feels harrowing. *(video 1)*

### MDA: Mechanics → Dynamics → Aesthetics

Three layers, each causing the next (Hunicke, LeBlanc and Zubek, 2004): *(video 3)*

- **Mechanics:** rules, systems and stats in the code.
- **Dynamics:** how players behave in response.
- **Aesthetics:** what players feel. Name it with a strong word such as *powerful, tense, crafty, curious, cooperative* or *flustered*. "Fun" isn't specific enough.

Designers change only the mechanics; the rest follows. Raise max ammo and players shoot wildly and feel reckless and unstoppable. Cut it and they hunt for ammo and feel cautious and afraid.

- **Mechanics can undercut each other.** The Callisto Protocol limits ammo so you feel weak, then gives you a one-button stealth kill.
- **The wanted feeling can change** over a game, such as from weak to strong. The mechanics should change with it.
- **Feelings are subjective.** A score makes one player competitive and another feel judged.
- **Predictions need playtesting.** Some surprises fit the vision and can stay, such as flying cars in Rocket League. Others are **degenerate strategies** that work against it. In Alien: Isolation, players dashed to the next checkpoint and died on purpose to escape the alien.

### The vision statement

**A vision is the one feeling or experience the whole game serves.** It's the lodestar for judging every mechanic: does this create the feelings we want, or clash with them? *(video 3)*

- Examples: Subnautica's "thrill of the unknown", DOOM (2016)'s "push forward combat", FTL's "recreate the atmosphere of commanding a starship".
- **Habits from other games pull against it.** Flower once had levelling, spells and time limits, and cut them all because they worked against calm. Jenova Chen: "fun doesn't always help the emotion you want to deliver."
- **Everything points the same way,** including music and art. Dead Space's first score made players feel heroic instead of scared and was redone.

### Mechanics are the language of games

*(video 11)*

- **What each character can and can't do in play is the story.** In The Last Guardian the boy can't fight, and Trico can't pass stained-glass eyes until the boy breaks them, so they depend on each other. BioShock Infinite says Elizabeth needs protecting while combat shows her invincible.
- **Meaning sometimes costs fun.** Trico ignoring commands sells it as a living animal and frustrates many players. That's a deliberate trade.
- **Design by subtraction** (Fumito Ueda): remove everything that doesn't serve the core idea.

## 2. There are no right or wrong mechanics

- **Judge a mechanic only by whether it serves the experience,** not by whether it's trendy or old-fashioned. *(video 1)*
- **Borrow a mechanic only after understanding why it works in its own game.** Alien: Isolation started with automatic checkpoints because every game had them, and they made players careless. Manual save stations that take a few seconds made "saving become tense". *(video 3)*
- **Treat genres loosely.** Using one game as a checklist produces clones. *(video 1)*
- **Good systems are usually simpler than they look.** The best answer to a complex problem is whatever gives the player the most interesting experience. *(video 1)*

## 3. Know your audience

- **Tune for the target audience.** Spider-Man's easy swinging disappointed a hardcore player but gave its casual audience a great power fantasy. *(video 1)*
- **Optional content serves the most skilled,** like Portal's advanced chambers. *(videos 1, 2)*
- **Assist options can coexist with the intended experience** if you first explain how the game is meant to be played, as Celeste does. *(video 1)*

### Who gets to be awesome *(video 7)*

A game can **give** a fantasy (Spider-Man: simple inputs, flashy results) or make players **earn** it (DOOM Eternal). An earned one satisfies more but shuts out players who can't reach the skill it needs.

**Skill floor** is the skill needed to do okay. **Skill ceiling** is the most skill a player can show. **Aim for a low floor and a high ceiling,** like Bayonetta.

Ways to serve every skill level:

1. **Assists, not only difficulty.** Forza's assists make driving easier without making rivals worse. Difficulty settings rarely change how complex a game is.
2. **Reward mastery without requiring it.** Mashing in Bayonetta looks great, and deep combos are there for those who want them.
3. **Add complexity over time.** Ori starts with jumping and builds up a full moveset.
4. **Prepare players for failure through framing.** Skate casts you as an amateur, so its learning curve fits. DOOM Eternal casts you as a god and has you die to basic demons.
5. **Offer several ways to win.** Hades' weapons vary in difficulty, and slow permanent upgrades let players win through time instead of skill.

These should also **pull players toward growth.** Forza gives less XP with assists on.

## 4. Economies *(video 5)*

An economy is how resources flow through a system. Coins, materials, XP, ammo and health all count.

| Entity | What it does | Design levers |
|---|---|---|
| **Tap** | Creates resources (mob drops, ore, timers) | **Taps steer behaviour:** put rewards on what you want players doing. Flow rate sets scarcity. A broken tap is an exploit |
| **Inventory** | Stores resources | A cap forces decisions and stops hoarding |
| **Converter** | Exchanges one resource for another (shops, crafting) | Conversion cost × tap output = pacing |
| **Drain** | Removes resources for good (durability, ammo, hunger) | Slows power growth, pushes players to act or vary strategy, adds risk |
| **Trader** | An agent with its own stock and prices | Needs a check on runaway profit: supply and demand (Moonlighter's prices drop when you flood the market) or risk (Animal Crossing's turnips) |

**Number of currencies.** Few currencies spent on many things create hard decisions (Metro Exodus has 2 materials). Many currencies with one use each remove them (Ghost of Tsushima has 13), though they suit exploration or making some conversions rare. Our caveat, not GMTK's: where players trade with each other, one universal currency becomes an exchange rate that can be optimised.

**Grinding is a positive loop:** spend output to get stronger at producing output. It can be the fun itself. When it isn't, there are three fixes:

- **Turn it into a puzzle.** Factorio and Stardew make efficiency the challenge.
- **Add a negative loop.** Elden Ring's rising level costs (about 10 guards for level 10, hundreds for level 50) make farming easy enemies pointless.
- **Add a drain.** Losses send players back to the tap without making them stronger.

**Fixes have side effects.** The Witcher 3 stopped cow farming by spawning a level-27 monster. High-level players then farmed that monster's head, so it was patched to spawn only once.

## 5. Feedback loops *(video 9)*

- **Positive loops compound.** Success brings success (Call of Duty killstreaks) and loss brings loss (chess pieces). They end stalemates, but create runaway winners and death spirals.
- **Negative loops pull back toward balance.** Mario Kart gives the best items to players at the back. They create comebacks, but can feel unfair to whoever is winning.
- **Persistent games magnify loops.** In XCOM, veterans survive and grow while rookies die and are replaced by rookies, with no easy area to retreat to.
- **Pair a positive loop with a negative one.** Pyre gives XP even for losing, and periodically frees your strongest characters for good, which is the goal of the game. Civilization offsets conquest with unhappiness and the cost of a larger empire, and other nations gang up on the leader.
- **A negative loop must never make success the worse choice.** Tell players the game gets harder when they do well and good players learn to make mistakes. Resident Evil 4 never revealed its dynamic difficulty. In Pyre, winning is always better.
- **Dampen the loop** (in Black Ops, killstreak rewards don't count toward further killstreaks) or **add a counter** (Mario Kart 8's horn against the blue shell).
- **Separate rewards for skill from progression.** Donkey Kong's KONG letters unlock harder bonus levels instead of lives, so skilled players get challenge rather than power they don't need.

## 6. Steering player behaviour *(video 10)*

Soren Johnson: "Given the opportunity, players will optimise the fun out of a game." They take the most reliable path even when it's boring: grinding, repeating one tactic, playing slow and safe.

- **Encourage what you want instead of punishing what you don't.** XCOM 2's turn timers worked but were hated and scaled back. World of Warcraft's beta cut XP for long sessions, and players hated it until it was **flipped** into a rest bonus for time away, with the same numbers. Reward a fast finish instead of punishing a slow one.
- **Encourage through moment-to-moment mechanics.** DOOM's glory kills give health and pull you toward demons. Burnout fills your boost for driving dangerously.
- **Encourage through scores and grades.** Tony Hawk gives fewer points for repeated tricks.
- **Discourage without forbidding.** Keep a safe tactic useful in some situations without letting players depend on it. Add grenades or breakable cover rather than removing cover. Instant failure throws away exciting moments like being spotted and getting away.
- **Give each system a presence proportional to how much it matters.** Mark of the Ninja's deep combat told players fighting was important, so they abandoned stealth. Simplifying combat fixed that.

## 7. Solving design problems *(video 4)*

**First find the real problem.**

- **Look for the root cause behind the symptom.** Dying Light's director asked for more weapon durability. The real problem was that players killed only a few zombies per weapon, so the designer lowered zombie health and left the economy alone.
- **Agree on what the problem is.** Astroneer's designers argued over whether crafting was too simple or too complex. It was both: a shallow overall loop and fiddly machines. Seeing that let them fix both together.

**Then try these approaches:**

1. **Iterate quickly.** Diablo 3 went through several weak potion fixes before health orbs. Build ideas you don't expect to ship, because they teach you about the problem.
2. **Identify the levers.** Range, damage, accuracy and headshots define Halo 3's sniper rifle, so those were off the table. Time between shots went from 0.5s to 0.7s. Sometimes the lever you ruled out is the answer.
3. **Make big changes.** Sid Meier: "double it, or cut it in half." Tiny 5% tweaks may never reach the answer in time.
4. **Flip it.** Shovel Knight's pay-to-save checkpoints punished beginners. Flipped, saving is free and experts can break checkpoints for money.
5. **Fix it somewhere else.** The Last of Us moved upgrades from a menu to benches in the world, so players saved up and upgraded the weapons they liked.
6. **Solve several problems at once.** New Super Mario Bros. Wii's bubble fixed waiting after death and let weaker players float through hard sections.
7. **Study how different players behave.** In Gears of War, experts land perfect reloads and novices empty the clip. Secretly stronger last bullets gave novices a matching boost.

**Then check the solution:**

- **Second-order effects.** Nerfing Rainbow Six Siege's shotgun hurt defenders, so rounds were shortened to compensate.
- **Constraints.** Prey needed a late enemy with no budget, and its invisible poltergeist became a favourite.
- **Retest without telling testers what changed,** so they aren't biased.

## 8. Build, test and iterate

### Ideas are worth nothing until built *(videos 1, 8)*

- "Our brains are truly bad video game simulators." Flaws show only once an idea is real.
- **Fail fast, follow the fun** (Marc LeBlanc). Build something, then let it show you where to go. Ape Out began as a stealth game until throwing guards was the best part. Without fast cycles it drags on: Heat Signature took years to find its core.
- **Speed up the cycle** with prototypes, placeholder art and in-house tools.
- **One unchangeable anchor focuses exploration.** Journey changed constantly but was always about love.

### Playtesting is an experiment *(video 2)*

Valve: "we see our game designs as hypotheses and our playtests as experiments to validate these hypotheses." The cycle is goal, design, playtest, evaluate, repeat. Write the predicted behaviour and feeling down before the playtest, so it can confirm or refute them.

1. **Test early,** with placeholder art. Problems found late get only band-aid fixes.
2. **Test often.** Many tests show trends instead of outliers.
3. **Stay quiet and watch.** Body language tells you more than interviews. Take testers' problems seriously and ignore their suggested fixes, because they don't know your vision or constraints.
4. **The designer runs the test.** Watching motivates fixes and inspires ideas.
5. **Test with the right people.** Hardcore players wanted a harder GLaDOS fight that most Portal players found frustrating. They got optional challenge maps instead.
6. **Challenge your assumptions.** The easiest puzzle in Portal felt the most climactic, because of time pressure and drama.
7. **Feedback is data, and you interpret it.** Bend to every tester and you get "design-by-committee sludge". Use testing to check whether you're hitting a clear goal.

This suits linear, hand-crafted games best. Data such as heatmaps may suit other kinds better.

## 9. Keep re-checking the lessons *(video 1)*

"Never take some game design lesson as gospel. Especially if it's coming from a YouTuber." Check whether each lesson holds for this particular game.
