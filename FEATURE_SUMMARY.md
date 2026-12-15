# Zero Point Systems — Block & Item Reference

*A tech mod with computers, radios, production machines, and control systems.*
Built for Forge 1.20.1 (modId `zps`). Requires Kotlin for Forge 4.11+ at runtime (the Kelvin gas
library is bundled inside the jar). This document catalogs every functional block, then functional
items, then resource/decorative blocks and crafting materials.

---

## 1. Functional Blocks

### 1.1 Power / Cable Network

The cable power network is a block-graph system: components connect face-to-face only
when they share the same cable standard and agree on how many parallel **channels** the
connection carries. Each block spans a fixed number of independent channels (a plain
cable carries 1, dense cables and most panels carry 4, the Octo-Controller 8, the
Dodeca-Controller 12). Signals are routed per-channel by a flood-fill that discovers the
**terminals** reachable on each channel. Terminals (transformers, converters, controllers,
panels, levers) are the endpoints that actually source or sink either a redstone value
(0–15) or Forge Energy (FE); plain cables and separators are pure conductors.

#### Cable (`cable`)
- Basic single-channel conductor carrying one signal (redstone or FE routing); auto-connects to any adjacent network component on all six faces.
- Does nothing on its own — it only links terminals together; its model sprouts an arm toward each connected neighbor.
- Can be upgraded in-world by right-clicking with Cable Insulation, a Catwalk, or Space Grating, which locks its current connections and prevents new ones.

#### Dense Cables (`dense_cables`)
- Bundles 4 independent channels through a single block, routing four separate signals in the footprint of one cable.
- Connects on all six faces to other dense cables, dense cable separators, and 4-channel terminals (switch panels, controllers).
- Accepts the same insulation/catwalk/grating surface upgrades as a normal cable.

#### Dense Cable Separator (`dense_cable_separator`)
- Transition block that splits a Dense Cable's 4 channels out to four individual cables (or merges four cables back into a dense bundle).
- Has a facing side that mates with the dense cable; the four perpendicular sides each map to one of the four channels.
- Rotate with Shift + Right-Click (or a Create wrench) to cycle which perpendicular cable maps to which dense channel.

#### Dense Cable Compressor (`dense_cable_compressor`)
- Packs a Dense Cable's 4 channels into one plain cable signal, and unpacks it back, both ways at once. Redstone only.
- Each dense channel is one bit of the plain signal, channel 1 the lowest: on at any strength above 0, so channels 1 and 3 on read 5. Unpacked, each bit turns its channel on at 15 or off.
- The facing side mates with the dense cable, the opposite side with a plain cable; the other faces don't connect. Each side hears only the other senders on its channels, so a signal can't echo back and hold itself on.

#### Step-Up Transformer (`stepup_transformer`)
- Energy **source** for the network: each tick it pulls FE out of the block it faces into an internal buffer (up to 4096 FE/t).
- Distributes buffered FE across the network's main channel to all connected Step-Down Transformers, splitting energy proportionally among them.
- A network terminal; connects to cable on all sides except its energy-input (facing) side.
- ⚠️ If a Redstone Converter shares the same network while the transformer holds energy, the converter is overpowered and (per config) explodes — never mix FE and redstone into a converter.

#### Step-Down Transformer (`stepdown_transformer`)
- Energy **sink** counterpart: receives FE routed over the network and pushes it into the FE-accepting block it faces.
- A network terminal; connects to cable on all sides except its energy-output (facing) side.
- Tracks recent throughput (FE/t) for the HUD readout, clearing to zero when transfer stops.

#### Redstone Converter (`redstone_converter`)
- Bridges vanilla redstone and the cable network: reads the redstone signal on its facing side (also settable via the `set_redstone` script command) and transmits that strength over the network.
- Re-emits redstone signals received from the network as real redstone power out its back face.
- A network terminal that connects to cable like a transformer (all sides except facing).
- ⚠️ Cannot tolerate FE — if a Step-Up Transformer feeds energy onto its network it is overvolted and destroyed (configurable).

#### Octo-Controller (`octo_controller`)
- Rideable seat with 8 independent redstone outputs; right-click to mount, then WASD/arrow keys drive the eight channels.
- Each channel can be rebound to a key, a gamepad button, or a gamepad stick/trigger direction; sticks and triggers give analog 1-15 strength (Dodeca-Controller too).
- Sources signals onto an 8-channel network split into two 4-channel groups — one exits the back face, the other the bottom face (each via Dense Cables).
- Lets a single seat command up to eight separate circuits at once.

#### Dodeca-Controller (`dodeca_controller`)
- Rideable seat with 12 independent redstone outputs — the larger sibling of the Octo-Controller.
- Distributes its 12 channels as three 4-channel groups exiting the back, left, and right faces (each mates with Dense Cables).
- Right-click to ride; player input sets the twelve output strengths flowing to downstream terminals.

#### Switch Panel (`switch_panel`)
- A wall/floor/ceiling-mountable panel of 4 toggle switches ("4 levers in 1"), each driving one output channel.
- Clicking a quadrant of the front face flips that switch — full redstone (15) when on, 0 when off.
- A 4-channel terminal that connects out its back (mounting) face via Dense Cables.

#### Graduated Lever (`graduated_lever`)
- Wall/floor/ceiling panel for analog redstone: outputs an adjustable 0–15 strength on a single channel.
- Click the upper half of the front face to step up, the lower half to step down (click pitch rises with strength).
- A single-channel terminal that connects out its back face via plain Cable.

#### Cable Insulation (`cable_insulation`)
- Applied to bare cables (right-click a cable with it) to sheath them: the cable locks to its current connections and forms no new ones.
- Renders as a full solid block wrapping the wire; breaking the insulation pops it back as an item and returns the cable to bare.
- Companion surface treatments — Catwalk (walkable top) and Space Grating (see-through) — similarly restrict cable connections.

### 1.2 Data / Light Pipe Network

The light-pipe network is a text-based signal system. **Data Cables** carry short text
strings between connected terminals: a single sender broadcasts to every receiver, and if
two senders share one cable the data scrambles into garbled characters. Atop this, the
**Serial Bus** and **Script Terminal** form a scripting system — the terminal holds a list
of commands that, when powered by redstone, dispatch one line at a time down the cable to
each Serial Bus, which runs the line as a `zps` script against the machine directly in
front of it (e.g. `set_redstone`, `set_page`, robotic-arm `take_items`/`use`,
`set_frequency`). Scripts can branch on getters that read the target block. **Radios**
carry the same text wirelessly over frequencies 1–64, where higher frequencies reach
farther but demand a taller Radio Antenna. With Create installed, Ponder collects these
blocks under the **Cable Components** and **Data Cable Components** tags, and a block's
Ponder page lists the script commands and getters that block accepts.

#### Data Cable (`data_cable`)
- Carries text/data between light-pipe blocks; data fed to one input is sent to all connected outputs.
- A minimal setup is one sender and one receiver joined by cable.
- If more than one active sender shares the network, the merged output is randomized/garbled rather than cleanly combined.

#### Serial Bus (`serial_bus`)
- Receives text over a Data Cable and executes it as a `zps` script command, targeting the block directly in front of its interface face.
- A leading `/` is stripped and the target's coordinates are auto-injected, so scripts act on "the block in front of me."
- If it faces a Create `display_link` instead, it forwards its text to that link, which offers two sources — *Raw Input Data* (the live text on the cable) and *Stored Display Text* (a value written by the `set_display_text` script command and held until changed).
- The physical bridge between a Script Terminal's commands and the machine being controlled.

#### Script Terminal (`script_terminal`)
- Opens a GUI (right-click) for a multi-line script, plus a loop toggle and a per-command delay (2/4/8/16 ticks).
- On a redstone signal it dispatches commands in sequence — one per delay interval — each running once for every connected Serial Bus, evaluated against the block in front of that bus.
- Supports control flow and getters (e.g. `if block == minecraft:piston[facing=up] set_redstone 15`), `wait <n>` pauses, and looping while power is held.
- Resolves relative/local coordinates (`~ ~ ~`, `^ ^ ^`), and when an Address Pad book is inserted, resolves `@name` labels to stored coordinates.
- A leading block of `#def name = expression` lines declares reusable aliases (including `value_of(...)` getter expressions) that later commands expand, with in-editor suggestions and diagnostics for bad or conflicting declarations.
- `#var name = literal` declares a variable the terminal keeps between lines: a Serial Bus answers with `request_value <value>` in the blank tick after a command, and `receive_value <name>` stores the answer, so a reading at one machine can drive commands at another.
- Scripts can program other terminals: `load_script <text>`, aimed at a Script Terminal, replaces its script as if a player loaded it from a `.mungus` file, with `\n` line breaks and an optional `# 4t REPEAT` first line setting its delay and mode; the `script_contents` getter reads a terminal's script back in the same form, so scripts can copy terminals.
- Accepts an Address Pad item (Shift+right-click to remove); the pad drops when the terminal is broken.
- `ship` reads the Valkyrien Skies ship or Sable sublevel the target is on, with the same words on both mods: `name`, `id`, `pos`, `world_vel`, `local_vel`, `ang_vel`, `local_ang_vel`, `com`, `mass`, `bounding_box`, plus `dir_to_local <vec>` / `dir_to_world <vec>` and `pos_to_local <pos>` / `pos_to_world <pos>`, which transform a direction or position between world space and ship space. Inside a phys tick program they read the physics step itself.
- Failing commands are ignored; the `ScriptCommandFailureBehavior` server config switches between silent failure (default) and a concise log line naming the command and reason.

#### Data Lectern (`data_lectern`)
- Holds a written or writable book and outputs the text of its current page onto the Data Cable network as a sender.
- Emits a redstone signal scaled to the current page position (like a vanilla lectern), with a GUI for turning pages.
- Readable/writable by scripts: `page_number`/`page_contents` getters and `set_page`/`write_page` executors target it (and vanilla lecterns).
- Right-click opens the page GUI; Shift+right-click takes the book back out into your inventory.

#### Data Transcriber (`data_transcriber`)
- When powered, copies the text arriving on its Data Cable input onto the current page of a book in the (Data) Lectern directly below it.
- Requires a writable book; if the incoming data changes while still powered, it advances to the next page before writing (adding pages up to 100).
- Plays a cartographer work sound on each successful write.

#### Text Display (`text_display`)
- Receives text from a Data Cable and renders it on the block face for players to read.
- Emits a redstone signal proportional to how full the display is (text length vs. capacity).
- Adjacent Text Displays auto-merge into larger multi-block screens, any rectangle up to 3×3, to show more text.
- Text is laid out proportionally with word-aware line breaks that stay aligned across the blocks of a merged screen, and holds up to 3,600 characters.

#### Data Comparator (`data_comparator`)
- Compares the text from two Data Cable inputs and outputs redstone based on the selected mode; Shift+right-click cycles the mode.
- **Equals**: powered when the inputs match exactly. **Contains**: powered when the first input contains the second. **Greater Than**: powered when both parse as numbers and the first is larger.
- Inputs are trimmed before comparison, so surrounding whitespace is ignored.

#### Data Combinator (`data_combinator`)
- Merges two Data Cable inputs (Input A left, Input B right) into a single output on the back face; Shift+right-click cycles the mode.
- **Append**: passes a single input through, or appends Input B after Input A when both are present.
- **Replace**: passes Input A through, substituting the first `%s` in it with Input B when both are present.

#### Radio Transmitter (`radio_transmitter`)
- Takes the text on its Data Cable and broadcasts it wirelessly on its current frequency.
- Tune the frequency (1–64) with Shift+right-click or a Create wrench; higher frequencies reach farther but require a taller Radio Antenna stacked on top.
- Transmission only activates when the antenna is tall enough for the chosen frequency; otherwise it goes silent.

#### Radio Receiver (`radio_receiver`)
- Picks up transmissions on its tuned frequency and outputs the received text onto its Data Cable as a sender (polls ~every 8 ticks).
- Tune the frequency (1–64) with Shift+right-click or a Create wrench; higher frequencies need a taller Radio Antenna.
- Overlapping transmissions mix their characters weighted by signal strength, so weak or distant signals come through partially garbled.

#### Radio Antenna (`radio_antenna`)
- Stacks vertically into a pillar atop a Radio Transmitter or Receiver; the stack height sets the maximum usable frequency and range.
- Required height scales with frequency (`freq/20 + 1.5` blocks), so high frequencies demand tall towers.
- The topmost antenna renders a wider cap; placing/removing antennas updates the radio's signal strength automatically.

#### Loudspeaker (`loudspeaker`)
- A light-pipe terminal that speaks/announces the text data arriving over its Data Cable.
- Driven from the data network, so scripts and radios can route messages to it for audio output.

### 1.3 Production Machines

#### Rolling Mill (`rolling_mill`)
- Consumes FE to process `zps:rolling` recipes: rolls metal ingots into rods and metal nuggets into wire (copper/aluminum/gold nuggets → wire; space metal ingot → rod).
- Recipes set their own cost and duration (wires ~120 ticks, space metal rod ~200 ticks, all at 32 FE/tick); receives up to 512 FE/tick into an 8,192 FE buffer and holds progress when power runs out.
- One input + one output slot with a GUI; hoppers/pipes may insert only into the input and extract only from the output, and a working blockstate drives the spinning-roller animation.

#### Assembler (`assembler`)
- Automated crafter built around a 5×5 ghost "pattern" grid that defines a recipe; resolves the mod's own `zps:shaped_5x5` recipes, vanilla shaped/shapeless recipes, and Create mechanical crafting when Create is installed.
- Runs only while receiving redstone, drawing 16 FE/tick over a 20-tick cycle; pulls matching items from its 12-slot input buffer and deposits the result in its single output slot.
- Pattern cells can be stamped manually in the GUI or set programmatically via the `set_recipe` script command, which enables tag-aware ingredient matching (any item in a tag).
- Receives up to 512 FE/tick into an 8,192 FE buffer; automation inserts into the input buffer and extracts from the output only.
- JEI lists it as the workstation for 5×5 and vanilla crafting recipes, and its "+" transfer button stamps a shown recipe straight into the pattern grid (refusing, with a message, any layout the grid cannot hold).

#### Impact Piston (`impact_piston`)
- Heavy stamping machine that acts on the block directly **beneath** it: while powered it winches a central rod upward over 20 ticks at 64 FE/tick, then drops it in 3 ticks, and the landing applies a `zps:impact` recipe to the struck block.
- Losing redstone power freezes the rod where it is (a resumed stroke still costs a full raise) and lets it settle back down limply; a stroke that reaches the top is committed and always lands, whatever the signal does meanwhile.
- Energy only — no inventory: 8,192 FE buffer receiving up to 512 FE/tick, exposed on every face. Right-click opens a plain energy readout, and JEI shows every impact recipe under an "Impact Piston" tab.
- Built-in recipes crack stone/deepslate/nether/polished-blackstone bricks and deepslate tiles, shatter any `#forge:glass` into nothing, and pound cobblestone → gravel, sandstone → sand, red sandstone → red sand. The three crushing recipes have a 1-in-20 chance of leaving a *suspicious* block instead, pre-buried with 1–2 random nuggets drawn from a per-material tag (`zps:resources_in_cobblestone` / `_sandstone` / `_red_sandstone`).
- Ores are covered automatically: one recipe keyed on `#forge:ores_in_ground/stone` pounds any stone-hosted ore, modded ones included, into suspicious gravel holding what the ore would have dropped to a Fortune II pickaxe. It works through a result's `buried_drops` field (`{ "fortune": 2 }`), which rolls the struck block's own loot table at the moment of impact instead of burying a named item.
- JEI lists what a suspicious result may be hiding as item icons under "May contain:", read from the result's `buried_item`. Those items also count as outputs of the recipe, so looking up how to obtain a nugget or a raw ore leads to the Impact Piston. For the ore recipe that is the `zps:stone_ores_in_ground_drops` item tag, which nobody maintains by hand: at the end of each data load the server fills it with the items named in the loot table of each block in `#forge:ores_in_ground/stone` (raw iron, diamond, and so on, minus the silk touch branch that returns the ore itself). Datapacks can still add to it.
- Paired with a cobblestone generator and a Sieve, this makes some raw resources renewable: the piston pounds cobblestone into gravel — occasionally suspicious gravel — which falls through the Sieve below and gives up its buried copper, aluminum, and iron nuggets. Nine of each craft back into an ingot, so a single automated loop yields **copper, aluminum, and iron** indefinitely. The sandstone recipes do the same for iron and lithium (from sand) and gold and copper (from red sand), given a renewable sandstone supply.

#### Sieve (`sieve`)
- A five-slot pan (hopper-style inventory) whose frame collides but whose mesh does not: players and mobs stand on top, while everything else drops through — slowed as it passes.
- Falling blocks that fall through are **sifted** — a falling suspicious sand/gravel surrenders its buried loot into the sieve's slots and continues falling as plain sand or gravel; anything the sieve cannot hold spills on the ground.
- Storage only for now (no processing recipes); exposes its inventory to hoppers and pipes and drops its contents when broken.
- Crafted on a 5×5 grid — either in the Assembler via `zps:shaped_5x5`, or on a Create mechanical crafter when Create is installed.

#### Robotic Arm (`robotic_arm`)
- A scriptable arm that moves its hand to any block within 4 blocks, taking 15 ticks per move and consuming 8 FE/tick while moving (8,192 FE capacity, receive-only).
- Controlled by script commands from an adjacent Serial Bus: `take_items`, `put_items`, `use`, `shift_use`, `drop_items`, `break` and `silk_break`; accepts a new instruction about every 16 ticks.
- Carries a single held stack and acts through a fake player, so `use`/`shift_use` can right-click blocks, place blocks/items, and fill or empty buckets with fluids at the target. `break` mines the target instantly as an iron pickaxe would (`silk_break` with silk touch), catching the drops in the hand.
- GUI settings control the per-action item count (1–64) and a range-preview toggle; transfers visually open chests/barrels/shulkers during the move.
- Range and interaction are Valkyrien Skies-aware, working across ships via world-space projection.

#### Incomplete Robotic Arm (`incomplete_robotic_arm_0` / `_1` / `_2`)
- The three placement/build stages of the Robotic Arm: right-click each with a Robotic Arm Segment to advance (0 → 1 → 2 → finished `robotic_arm`), consuming one segment per stage.
- Share the finished arm's collision shape and play a repair sound/particles per segment; completing the arm grants the `robotic_arm_completed` advancement.
- Purely inert until completed — no work, energy, or item storage.

#### Beam Collector (`beam_collector`)
- A six-way directional machine that projects a tractor beam, pulling items, entities (players included), particles and piston-pushable blocks toward its mouth. Runs while any block of it has a redstone signal and it has FE.
- Blocks sharing a facing join into a square panel: 1x1, 2x2 or 3x3. Panel size sets the beam's width, its reach at full signal (8 / 15 / 30 blocks), its pooled storage (9 / 15 / 21 slots) and its FE buffer (8,192 FE per block, receive-only).
- Each 1x1 column of the beam takes its nearest block, one at a time on a cooldown: blocks a piston could push come loose as falling blocks and are carried in, blocks a piston would break are broken and their drops carried in, and anything else (obsidian, block entities) ends the column and shields what is behind it.
- Items and pulled blocks that reach the mouth are stored as themselves (stone stays stone); a suspicious block gives up its buried loot first. Blocks are only pulled loose while there is room for them. Automation can extract from any block of the panel but not insert.
- Living entities are drawn to the mouth and held there. Only creative flight resists the pull.
- Costs `columns x range x 8` FE per tick while running (64 for a single block at full range, 2,160 for a 3x3) and nothing else: what the beam is pulling never changes the cost.
- Range is set by the strength of the redstone signal, each size spreading the fifteen steps over its own reach: a single block gains a block of range on every odd strength (up to 8), a 2x2 has a block a step (up to 15), a 3x3 two (up to 30). The GUI is the size of a chest's and shows the inventory and energy, with nothing to set. It has no script commands or getters and no config: it is run entirely by redstone, and its numbers are fixed. Every ripped block passes a fake-player interaction check and a cancellable break event, and the `zps:tractor_beam_immune` block and entity-type tags exempt things outright.
- Works across Valkyrien Skies ships. A panel on a ship pulls entities, items and blocks from its own ship, from the world and from other ships, keeps what it carries moving with the ship, and draws its beam on the ship. A panel in the world pulls blocks off any ship that passes through its beam. Blocks on other ships are found by casting rays down each column with the level's own raycast, which Valkyrien Skies extends across ships. Falling blocks do not collide while a beam carries them, so they cannot jam on the way in; collision returns a tick after the beam lets go.

### 1.4 Power Generation & Storage

#### Combustion Generator (`coal_burner`)
- Burns furnace fuel to generate 32 FE/tick.
- Buffers up to 8,192 FE and pushes up to 256 FE/tick out of any of its 6 faces into adjacent energy-accepting blocks; never accepts incoming FE.
- Has a GUI (fuel slot + energy/burn readout) and a lit blockstate while burning; contents drop when broken.

#### Power Cell (`power_cell`)
- Bulk FE battery storing up to 2,097,152 FE (~2.1M) per cell, transferring up to 16,384 FE/tick in and out of any face.
- Multiblock: cells placed in a square column (1×1 to 3×3 wide, up to 32 tall) merge into one battery in the same way as Create's fluid tank. Only capacity scales with the cell count (transfer stays at 16,384 FE/tick and item charging at 1,024 FE/tick); the whole structure shares one charge slot and GUI, reachable from any cell, and any face accepts/provides energy for the pool. Placing a cell on the top or bottom of a structure fills the whole new layer from the stack (sneak to place a single cell).
- Charges an inserted energy-capable item at 1,024 FE/tick via its charge slot and GUI, regardless of structure size.
- Emits a comparator signal proportional to fill and shows the fill visually: the end plates and inset walls are drawn only on the structure's outer faces, and one divider ring rises through the whole structure.
- The multiblock plumbing lives in `g_mungus.zps.multiblock` (`MultiblockPart`, `ConnectivityHandler`, `MultiblockBlockEntity`, `MultiblockBlockItem`) and is reusable for other blocks.

#### Creative Power Cell (`creative_power_cell`)
- Infinite FE source: pushes unlimited energy into every adjacent energy-accepting block each tick and never draws power itself.
- Charges an inserted energy item at 4,096 FE/tick through its charge slot; its GUI reports infinite stored energy.
- A creative/testing supply — it cannot be filled and has no finite buffer.

---

### 1.5 Gas Network & Fusion Reactor

Gas is simulated by the Kelvin library. Every gas block is a **node** with a volume, a pressure
ceiling and a temperature ceiling; gas is tracked per node as mass in kilograms, at a pressure
(Pa) and temperature (K), and flows along **edges** between face-adjacent nodes. Like the cable
network, an edge only forms when both blocks agree: each side proposes what it wants on the face
(a plain pipe, a check valve, a pump, an aperture) and the two proposals merge into one edge, so
a valve or a machine can impose its behaviour on a connection it shares with an ordinary duct. A
node pushed past its pressure ceiling explodes; past its temperature ceiling it is destroyed.
Edges are rebuilt from the blocks after a reload, so networks survive relogs.

ZPS registers two gases of its own — **Flux** (fusion fuel, hydrogen-like: very light, very high
heat capacity) and, when Clockwork is absent, stand-ins for Clockwork's **Aether**, **Steam**
and **Stellane** under Clockwork's ids so recipes and reactions work either way.
Kelvin's `kelvin:air` is always present.

Fire, lit campfires, torches, lanterns and lit candles (soul ones too) go out where the gas around them is
under a tenth breathable, in a room or outside, including on a ship or sublevel that flies into
such air. Flames leave the gas itself alone. An extinguished torch or lantern is relit with flint
and steel or a fire charge, and drops the torch or lantern it was.
Datapacks add flames of their own under `data/<ns>/zps/extinguishing/`, each file a map of block
state to the block state it goes out into (`"somemod:brazier[lit=true]": "somemod:brazier[lit=false]"`);
the vanilla torches and lanterns are listed there too, in `zps:vanilla`.

#### Gas Duct (`gas_duct`)
- The plain pipe: 1 m³ node, 12.5 cm bore, connects on every face and imposes nothing, so whatever a neighbour proposes (a valve, a pump) defines the edge.
- Bursts at about 16.4 MPa or 1,478 K. When a neighbour is blown away the face is left as a **leak** that bleeds gas into the world until something is placed against it again.

#### Gas Filter (`gas_filter`)
- An inline duct section with a mesh housing: same node, bore and limits as a duct, connects on every face and carries gas either way. Its right-click screen picks a blacklist of any registered gases, the same list as the Reactor Port's; blocked gases cannot cross any of its faces in either direction. The filter rides on the connection itself, so it combines with whatever the neighbour proposes (a check valve, a pump).

#### Vent (`vent`)
- A full-face plate bolted flat against whatever feeds it; the network joins on the back face only, so a vent always caps the end of a run. Placed facing the player like a dispenser (sneak to flip).
- Dumps everything at its node into the world every tick and draws a particle jet whose speed follows the pressure that pushed it out.
- A redstone signal shuts the outlet; the node keeps filling and its pressure keeps climbing until the signal drops.

#### Thruster (`thruster`)
- Burns Stellane fed into its back face and pushes the Valkyrien Skies ship or Sable sublevel it sits on away from its nozzle; does nothing in the world. Placed facing the player like a dispenser (sneak to flip).
- Always pushes the ship with its full thrust. Reads its placement against the centre of mass: lined up with it, it drives the ship straight without turning it; further off the line, it also turns the ship as a real off-centre thruster would, blending in smoothly.
- While driving straight, it also damps the ship's sideways drift across its thrust and pushes harder while the ship moves backwards against it, in proportion to its thrust. This fades out as the turning fades in, so a turning thruster doesn't fight the drift a turn brings.
- Redstone signal strength is the throttle: each level asks for a fifteenth more gas, and a starved feed gives less thrust than asked.
- Scriptable in step with the physics: `on_phys_tick command(...)` stores a command in the thruster and runs it in every physics step of its ship, until it is replaced or not re-sent for a second (20 game ticks); `thrust <0-1>` fires the thruster at that share of its full burn for the step, in place of the redstone signal; a step that runs no `thrust` goes by the signal. Physics-safe words (the `ship` words, maths, `thrust`, `thrust_vec`) run in the step itself, and other getters are read on the game tick before it; `thrust` and `thrust_vec` are the only executors allowed inside, so anything else is a syntax error. Gas is burnt on the following game tick for the throttle the steps actually used.
- Vector thrust: `thrust_vec <x y z>` inside `on_phys_tick` sets the push as a vector in the ship's own axes, its length the throttle (up to 1). The nozzle gimbals up to 45° off its axis (a 90° cone); a push outside the cone goes along its nearest edge, keeping only the part of the request along that edge. A step without `thrust_vec` pushes straight. The nozzle and its plume turn smoothly to follow the push.
- Dye groups: any dye, Dye Depot's included, paints a band on the thruster; thrusters of one colour on one ship all push as if they sat at the mean position of the group, so a group balanced about the centre of mass is lined up with it however its members are throttled or fed. Whether a group is lined up is judged on its total push, as one thruster's would be, so members pushing across each other cancel out rather than turning the ship. Idle members still count towards the position. Undyed thrusters push from where they are. An axe scrapes the dye off, as it does copper's oxidation.
- Fuels are data-driven `zps:thruster_fuel` recipes: the gas, its consumption in kg/s at a full signal, its thrust against Stellane's, the gas it leaves as, that gas's temperature and an orange or blue flame. Built in: Stellane (0.01 kg/s, orange) and Flux (0.01 kg/s, twice the push, blue), both leaving as Steam at 1200 K. Gases with no recipe pass through unburnt, drawn about four times as fast for half the push, and show as cold gas. A mixed feed shows all three through one plume. Everything is released in front of the nozzle, into a sealed room if there is one. JEI lists every gas under a "Thruster" tab.

#### Gyroscope (`gyroscope`)
- Turns the Valkyrien Skies ship or Sable sublevel it sits on with a pure torque, about the centre of mass wherever it is placed.
- Torque costs FE: a configurable FE per tick for each newton-metre exerted (default 0.1), with no limit but the FE held (200,000 buffer).
- Listens only to dense cables, never plain redstone: sneaking with an empty hand on a face cycles it through no input, input set 1 and input set 2 (marked by one or two pips on the port). Faces in one set share its four channels, each taking the strongest, so there are eight channels in all. Its screen sets the torque a full signal asks for and, for each of the eight channels, the ship axis it turns about (±X, ±Y, ±Z by the right-hand rule); signal strength scales it and channels add up.
- Scriptable like the thruster: `torque <x y z>` inside `on_phys_tick` turns the ship about that vector in its own axes, its length the share of the set maximum (up to 1), in place of redstone for that step.

#### Gas Gauge (`gas_gauge`)
- A dial plate bolted onto the back of a duct or machine; the needle reads the node behind it. Right-click sets the mode — **pressure** or **temperature** — and a lower and upper bound for the dial.
- Emits a comparator signal from 0 at the lower bound to 15 at the upper, so a network can be regulated with ordinary redstone.

#### Creative Gas Generator (`creative_gas_generator`)
- Pushes a chosen gas into its own node every tick at a chosen rate (up to 10 kg/tick) and temperature (1–1,000 K); a rate of zero is the off switch. Right-click opens the settings.
- Connects on its four horizontal faces only; the top and bottom never join the network.
- Auto pressure shutoff like the Vaporizer's: it skips any tick that would take its node past 90% of a duct's pressure ceiling and resumes once the line drains, so its own output never bursts a duct. Its node has no ceiling of its own, so gas pushed back into it cannot burst it either.

#### Vaporizer (`vaporizer`)
- Turns items into gas using `zps:vaporizing` recipes: a shapeless set of up to three items, one or more gas outputs in kilograms, a minimum machine temperature and a temperature cost per craft.
- The machine has its own temperature, starting at ambient (273.15 K). While a matching recipe is loaded but the machine is too cold, it spends FE from its 8,192 FE buffer to heat toward the recipe's minimum (40 FE per Kelvin, at most 80 FE/tick); once hot enough it vaporizes one item per ingredient, emits the gas at the temperature it reached, and then cools by the recipe's cost.
- The gas collects in the block's own Kelvin tank node (4 m³) and leaves through a single one-way outlet on the top face (no other face connects), so gas on the line can never flow back into the machine; vaporizing pauses at 90% of the tank's pressure ceiling instead of bursting the block.
- GUI shows the machine temperature (bottom-left, with a status tooltip), the FE bar, and a glass-fronted gas buffer whose tooltip lists each gas by mass plus the buffer's temperature and pressure. Automation may insert ingredients but never extract them.
- Built-in recipes: any ice (ice, packed or blue, via the `zps:ice` item tag) → Steam (375 K, costing 100 K); blue ice + lithium nugget → Steam + Flux (500 K, costing 150 K); ice + copper nugget → 0.7 kg air + 0.3 kg Stellane (700 K, costing 300 K); ice + iron nugget → 0.5 kg Stellane + 0.5 kg Steam (900 K, costing 300 K). Steam and Stellane are Clockwork's gases when Clockwork is loaded and identical stand-ins otherwise, like Aether; with Clockwork, Stellane burns with air back into Steam. JEI lists vaporizing recipes under a "Vaporizer" tab.

#### Air Compressor (`air_compressor`)
- Spends a constant 32 FE/tick (from an 8,192 FE buffer) to draw a fixed 0.05 m³/tick of whatever is above its top-face fan into its own Kelvin node, which leaves through a single one-way outlet on one side, set by which way it was placed (facing the player; sneak to flip). The volume is a server config value.
- The volume is fixed, not the mass, so output follows the gas at the intake: the biome's atmosphere outdoors, less of it in thin air at altitude, nothing in vacuum. The gas keeps the temperature it had where it was drawn from.
- Inside a sealed room it draws the room's own mix and removes it from the room, so a room thins as it runs, down to where the draw matches the room's leak.
- Pauses without spending FE when the fan is covered or underwater (air-permeable blocks such as grates count as open), when a redstone signal shuts it, or when its node would pass 90% of its pressure ceiling; it resumes by itself once the cause clears.
- GUI shows the FE bar and a glass-fronted gas window like the Vaporizer's, whose tooltip lists what it holds by mass with temperature and pressure.

#### Fusion Reactor (`reinforced_plating`, `reinforced_glass`, `reactor_port`, `heat_exchanger`)
- There is no controller block. A reactor exists the moment a cavity of air is sealed on every side by blocks in the `zps:reactor_wall` tag (Reinforced Plating, Reinforced Glass, the Reactor Port and the Heat Exchanger); only blocks with a face on the cavity count, and the interior may span at most 14 blocks in any direction. The whole cavity becomes one well-mixed Kelvin node with the shell's thermal mass folded in.
- **Reactor Port** is a wall block with a short pipe stub that joins the network on its outer face like any duct. Its right-click screen sets a direction and a gas filter. Everything mode-specific sits between the stub and the chamber: as an **input** it holds a check valve into the chamber, so gas goes in and never out (gas only enters while the supply line is at a higher pressure than the chamber); as an **output** it has no edge to the chamber at all and instead pumps gas out into its stub, so gas comes out and never goes in. The **gas filter** is a blacklist of any registered gases and applies in both directions, on the input valve and to what the output pump picks up; by default nothing is held back, so an exhaust that should keep the fuel in wants Flux blocked. The outer face carries a direction-specific indicator overlay that brightens with the redstone signal reaching the block. That signal opens the port: unpowered, the input valve is shut and the output pump stopped, and both open further as the signal strengthens, fully at 15. The output pump draws up to 5 g/tick at full signal (scaled linearly below it) of whatever passes its filter out of the chamber, cools it to 1,000 K so ordinary ducts can carry it, and stops once its line backs up past 8 MPa; the heat it strips is simply lost.
- **Heat Exchanger** converts between chamber heat and FE through its outer face, both ways, at 1 FE = 1 kJ and up to 4,096 FE/tick. It accepts FE only while the chamber is below 55,000 K (so a big power source cannot cook the chamber on its own) and only draws FE out while the chamber is above 55,000 K (so the exchangers never pull a running reactor down to where a cold dose of fuel quenches it).
- **Running it:** pump FE in through the exchangers to heat the chamber to ignition at **50,000 K**, then feed Flux. Fusion is a property of the gas, not the block: Kelvin's `flux_fusion` reaction converts 1 kg of Flux to 0.95 kg of Aether and releases 5 GJ wherever Flux is above 50,000 K, and is inhibited once Aether makes up 25% of the mix — which is what an output port with Flux blocked is for. The exchangers turn the resulting heat back into FE.
- **Failure:** the chamber melts above **200,000 K**, blowing out one wall block, setting fire to the surroundings and igniting anything alive nearby. It **bursts** when its pressure exceeds **24 MPa**, whatever its shape or size, with a blast that grows with how far over the limit it went. Removing a wall from a lit reactor breaches it the same way; a cold one simply dissolves and is rescanned.
- An **empty** chamber, one holding no more than 1 g of any gas, will not take heat from a Heat Exchanger, and after 20 ticks empty it loses 2% of its excess over ambient every tick until gas arrives. All three figures are server config values.
- Ignition and meltdown each grant an advancement to every player within 32 blocks. A lit reactor glows across its whole cavity surface on the client. Temperatures, exchanger limits, exhaust rate and burst ratings are all server config values.

## 2. Functional Items

#### Power Drill (`power_drill`)
- Powered iron-tier mining tool storing up to 128,000 FE and consuming 96 FE per block; mines and drops correctly only while charged, otherwise degrading to base mining speed.
- Effective on pickaxe- and shovel-mineable blocks, with a large Efficiency-V–like bonus on pickaxe-tagged blocks.
- Not damageable or enchantable; recharged via FE, shows a cyan energy bar, and flashes "LOW POWER" when empty.

#### Chainsaw (`chainsaw`)
- Powered cutting tool sharing the same energy system: 128,000 FE capacity, 96 FE per block, cyan energy bar, and "LOW POWER" warning.
- Effective on axe- and hoe-mineable blocks, with the bonus mining-speed boost on axe-tagged blocks (wood/leaves).
- Not damageable or enchantable; charged through FE rather than durability.

#### Address Pad (`address_pad`)
- Saves named block positions ("Addresses"): right-click a block to store it (max 15 entries; names limited to letters/digits/`.`/`_`).
- Right-click the air to open a GUI for renaming/removing saved Addresses.
- Right-click a Script Terminal to mount the pad, making its Addresses available as `@name` labels in scripts; suppresses normal block interaction while held.

#### Robotic Arm Segment (`robotic_arm_segment`)
- Construction component: right-click an Incomplete Robotic Arm to attach it, advancing the build until a complete Robotic Arm is formed.
- Doubles as an improvised melee weapon (+4 attack damage, −2.8 attack speed, +2 knockback).

#### Energy Storage Module (`energy_storage_module`)
- Non-functional crafting component (a plain item, no active behavior) used as a recipe ingredient representing a battery/energy sub-assembly (e.g. in the power drill, chainsaw, and power cell).

---

## 3. Resource & Storage Blocks

Ore and raw/refined material blocks. Most are ordinary storage/ore blocks, with a couple
of functional quirks noted.

- **Bauxite (`bauxite`)** — aluminum-bearing stone (andesite-like, netherrack sound); mined and smelted/processed into aluminum.
- **Lithium Ore (`lithium_ore`) / Deepslate Lithium Ore (`deepslate_lithium_ore`)** — ores that drop raw lithium and 3–7 XP when mined without Silk Touch.
- **Aluminum Block (`aluminum_block`)** — decorative/storage block of refined aluminum (copper-block-like).
- **Lithium Block (`lithium_block`) / Raw Lithium Block (`raw_lithium_block`)** — ⚠️ reactive: **explode when placed in or next to water**, discouraging naive storage near liquids.
- **Aluminum Plating (`aluminum_plating`)** — a metal building block that also auto-generates matching slab/stairs/wall variants.
- **Suspicious Red Sand (`suspicious_red_sand`)** — vanilla suspicious sand in red: brushes out into red sand and holds one buried item. Produced by the Impact Piston's red sandstone recipe.
- **Vanilla suspicious sand & gravel** are replaced with the same reinforced version — unlike vanilla they survive falling *and* being pushed by pistons with their buried payload intact, and now drop plain sand/gravel when broken (or when they fall somewhere they cannot land) rather than nothing.
- **Pointed dripstone drips powder snow** — a stalactite whose supporting block has powder snow on top drips into the cauldron under its tip, filling an empty cauldron and then topping a powder snow cauldron up one layer per drip, at the same rate and range as vanilla water drips (snowflake particles mark an active tip). Water and lava drips are unchanged.
- **Scooping snow from a powder snow cauldron** — sneak-use a powder snow cauldron with both hands empty to take one layer out as a snowball; a plain click behaves as before and bucket interactions are unchanged.
- **Snow golems fill cauldrons** — a snow golem standing in or on a cauldron adds a layer of powder snow to it each tick (empty cauldrons included), the same footprint its snow trail uses; gated by mob griefing like the trail.

---

## 4. Decorative / Non-Functional Blocks

A large family of purely cosmetic/structural building blocks (no logic beyond shape, light,
or collision). Grouped here as one set:

- **Space Plating (`space_plating`, `riveted_space_plating`, + all 16 dye colors, `chrome_space_plating`, `agate_space_plating`)** — the mod's core metal building blocks; each variant also generates matching slab, stairs, and wall pieces. Riveted plating is tougher (higher blast resistance).
- **Structural framing (`space_truss`, `space_scaffold`, `space_mesh_block`, `space_grating_block`)** — trusses, scaffolds, and see-through mesh/grating for industrial builds; the grating is non-occluding and hides seams against adjacent grating/grated cables.
- **Catwalk (`catwalk`) & Catwalk Stairs (`catwalk_stairs`)** — walkable metal platforms with thin top-layer collision (stand on top, pass underneath); stairs orient to the player and can double as cable-connection blockers.
- **Industrial Lights (`small_industrial_light`, `industrial_light`, `large_industrial_light`)** — mountable lamps in three sizes that emit light level 15 when lit (`LIT` blockstate) with distinct collision footprints.
- **Caution Blocks (`caution_block`, `radiation_caution_block`, `void_caution_block`)** — hazard-striped decorative marker blocks for signage and industrial theming.

---

## 5. Crafting Materials (Non-Functional Items)

Plain items that exist solely as recipe ingredients, with no active behavior:

- **Space-metal parts:** space_metal_ingot, space_metal_plate, space_metal_mesh, space_metal_rod, space_metal_pipe, space_metal_screw, space_metal_bolt, space_metal_spring
- **Metals & raw drops:** aluminum_ingot, aluminum_nugget, copper_nugget, raw_lithium, lithium_ingot, lithium_nugget
- **Electronic components:** capacitor, transistor, modulator, copper_magnetron, gold_magnetron
- **Wires & spools:** copper_wire, gold_wire, aluminum_wire, verdite_wire, empty_spool, copper_spool, gold_spool, verdite_spool
- **Sub-assembly:** energy_storage_module

All are registered as plain items used only as crafting inputs.