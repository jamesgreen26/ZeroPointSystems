# Changelog

Release notes for Zero Point Systems, newest first. The same notes go out for every Minecraft version.
`./gradlew publishMods` uploads the section whose heading matches the version being published.

## 2.7.2

- Added Gamepad support for the Octo- and Dodeca-Controller
- Added translations for Simplified Chinese, including the in-game script manual (credit: ChuijkYahus)
- Fixed incompatibility with Citadel lib

## 2.7.1

- Optimized thruster rendering
- Fixed thruster particles flickering at high speeds
- (1.20.1 only) fixed loudpseaker causing server shutdown to freeze

## 2.7.0

**Summary**
 - Kelvin dependency must now be installed separately
 - Sealed rooms filled with gas, per-biome gas
 - Thruster, air compressor, gas filter, cryo condenser blocks
 - Script commands backend rewrite

**Additions**
 - Atmospheres: biomes now have a gas composition, air thins with altitude, and the overworld above the build limit is an "Overworld Atmosphere" sky biome (configurable per dimension by datapack)
 - Rooms: sealed enclosures hold their own gas, leak through gaps (faster at high pressure), and carry entities along on Sable sublevels
 - Gas hazards: breathing unbreathable gas, and very hot or cold gas, now hurt (creative players are unaffected)
 - Fire, torches, lanterns, campfires and candles go out in unbreathable air; relight with flint and steel or a fire charge (datapack-extensible)
 - Stellane gas, with new Vaporizer recipes for ice + copper/iron nuggets
 - Script variables: "#var", with "request_value"/"receive_value" so a Serial Bus can send a value back to the Script Terminal
 - "load_script" executor and "script_contents" getter, so scripts can program other Script Terminals
 - "break" and "silk_break" Robotic Arm commands
 - "id" mapper for blocks and items, "as_char" mapper for ints
 - Script Terminal scripts can be saved to and loaded from .mungus files
 - ComputerCraft integration: peripheral methods from any mod become script getters and executors
 - Gas Thruster block: burns Stellane (or Flux, for twice the push) to propel Valkyrien Skies ships and Sable sublevels, with redstone throttle, data-driven fuels, and "on_phys_tick"/"thrust" script commands for control every physics step
 - Launch Platform block: turns what is built on it into a ship when powered
 - Air Compressor block: draws gas from the surrounding atmosphere or room
 - Cryo Condenser block: uses FE to cool down and freeze gas into items
 - Gas Filter block: a Gas Duct that blocks selected gases
 - Space Door, Large Space Door and Space Metal Ladder blocks

**Changes**
 - Kelvin dependency must now be installed separately
 - Script command language engine rewritten as a separate lib: MungusScript 
 - Various Script Terminal QOL features
 - Space Plating has connected textures
 - Text Displays merge into any rectangle up to 3x3, support font sizes, dyeing, and glow when used with a Glow Ink Sac
 - Text Displays now can show coloured pixels when text is wrapped with `<video_rgb></video_rgb>` or `<video_hue></video_hue>`
 - Octo- and Dodeca-Controllers have per-block keybinds (sneak + interact with an empty hand to choose them); global Channel A-L keybinds removed
 - "set_redstone" now emits like a repeater facing the target, and is clamped to 0-15
 - Creative Gas Generator connects on horizontal faces only and shuts off automatically before bursting ducts
 - Gas Gauge reads the surrounding atmosphere when not attached to a duct
 - Vents release gas into their own cell, creating a Room when in a sealed enclosure
 - Vaporizer rebalanced
 - Beam Collector recipe is more expensive
 - Serial Bus only opens its screen with an empty hand
 - Redstone Wand (debug item) removed

**Bugfixes**
 - Fix items duplicating when shipified
 - Fix redstone converters powering themselves
 - Fix ducts being broken by flowing water
 - Fix compatibility with Alternate Current
 - Fix connected textures with copycats and Clutter No More
 - Fix a couple specific cable connection issues and cable insulation rotation

## 2.6.4

- Fix incompatibility with other mods that add Brushable blocks
- Fix incompatibility with Mystcraft Reborn

## 2.6.3

**Changes**
- Make FE production and transfer rate configurable

**Bugfixes**
- Fix gas blocks not being breakable with a pickaxe

## 2.6.2

**Changes**
- Coal Burner renamed to Combustion Generator, and now accepts any furnace fuel
- Dirt-filled composter now reads comparator strength 9 instead of 15
- Reactor script commands now work at corner/edge blocks of the reactor enclosure

**Bugfixes**
- Robotic Arm drops items it cannot hold instead of voiding them
- (1.20.1) fix broken recipe for Reinforced Glass

## 2.6.0

**Additions**
 - Fusion reactors (Reinforced Plating, Reinforced Glass, Reactor Port and Heat Exchanger blocks)
 - Gas Duct block
 - Vent block
 - Gas Gauge block
 - Vaporizer block
 - Creative Gas Generator block
 - Beam Collector block
 - Impact Piston block
 - Sieve block
 - Suspicious Red Sand block
 - Script Commands Manual item
 - Players can climb into open Vents and crawl through Gas Ducts
 - "gauge_value", "reactor_pressure", "reactor_temperature" and "reactor_output" script getters
 - "split", "remove_line", "as_boolean", "&&" and "||" script mappers
 - Gas system integration with Clockwork 0.5.7+

**Changes**
 - Kotlin For Forge is now a required dependency
 - Power Cells placed in a square column (up to 3x3 wide and 32 tall) now join into one larger cell, and can be read with the new "stored_energy" script getter
 - Serial Bus has a new "Get" mode that reads a value from the block in front of it and sends it over the Data Cable, and has an improved screen with error logging
 - Data Lectern "get_page" and "read_page" script getters renamed to "page_number" and "page_contents"
 - Text Displays can be dyed
 - Robotic Arm changes: screen removed, can be manually given or emptied of items, and its range is now shown by crouching and looking at it
 - Assembler supports dragging ghost ingredients from JEI
 - Players visually stand instead of sitting at Octo-Controller and Dodeca-Controller blocks
 - Coal Burner and transformers now show average energy generation/transfer with Create's goggles HUD
 - Script Terminal reference manual reorganized into sections, with new Syntax, Basics, Collisions and Reactors pages
 - Improved cable performance
 - Full composters can be packed into dirt with an Impact Piston; collect the dirt by hand or with a hopper underneath
 - Brushable blocks (suspicious sand/gravel) can be pushed by pistons
 - Pointed Dripstone can fill cauldrons with Powder Snow
 - Snow Golems fill cauldrons with Powder Snow

**Bugfixes**
 - Fix sending unnecessary block updates
 - Fix Create Display Links not targeting Data Lecterns properly
 - Fix sublevel bounding box getter

## 2.5.1

**Additions**
 - Expression Aliases (Script Terminal feature for writing tidier scripts)
 - Shaped 5x5 recipes for the Assembler (not used to craft anything yet, but exists for modpacks)
 - New ponder tags: "Cable Components" and "Data Cable Components"

**Changes**
- Improved Text Display rendering
 - Enabled Jei "move items" button for the Assembler screen
 - Rebuilt ponder tag screen to prevent entries from overflowing the bounds
 - "Script-Capable Blocks" ponder tag screen shows getters and executors per block
 - Serial Bus now exposes two Display Link sources: `Raw Input Data` and `Stored Display Text`
 - Improved logging from script terminals - now disabled by default to prevent logspam (configurable)
 - Shift+use now takes the book out of a Data Lectern, instead of opening it
 - Updated the Script Terminal manual button icon

**Bugfixes**
 - Fix crash when scrolling long lines in the Script Terminal
 - Fix commands from different blocks shadowing each other when they share a name
 - Fix Loudspeaker audio not playing inside Sable sublevels
 - Fix script-capable blocks missing from their ponder tag

## 2.5.0

**Additions**
 - Robotic Arm block
 - Incomplete Robotic Arm blocks
 - Robotic Arm Segment item
 - Address Pad item
 - Coal Burner block
 - Power Cell block
 - Creative Power Cell block
 - Rolling Mill block
 - Assembler block
 - Copper Nugget item
 - Copper Magnetron item
 - Energy Storage Module item
 - Aluminum, Copper, Gold wire items
 - Power Drill item
 - Chainsaw item
 - "offset" script commands

**Changes**
 - New mod icon
 - Fusion library no longer a dependency
 - Renamed Data Cable block & item
 - Removed "Zero Point Systems" painting variant
 - Removed 15-line limit in Script Terminal
 - Changed crafting recipes for Cable & Data Cable
 - Radio blocks now support 64 different frequencies instead of 16
 - Script Terminal reference manual now only shows integration tabs for installed mods

**Bugfixes**
 - Fix chained Data Combinators producing no output
 - Fix lithium ores dropping the block without silk touch (1.21.1 only)
 - Fix "else if" script commands not resolving conditions properly
 - Fix ``/reload`` command causing duplicate script commands registration
 - Fix catwalk stairs Z fighting with adjacent blocks
 - Fix mod loading crashes with some Create addons

## 2.4.2

- Fix visual issues with Space Grating block (parity with 1.20.1)

## 2.4.1

- Fix Octo Controller and Dodeca Controller on Sable Sublevels
- Only load Sable script commands when Sable is present

## 2.4.0

- Allow catwalks to be placed on converters/transformers
- Allow Space Grating to be placed on cables/converters/transformers
- Increase FE transfer limit in stepup transformer
- Display energy transfer info when wearing Create goggles
- Fix loudspeaker sometimes not working
- Fix script terminal screen having no background
- (1.21.1) Add Sable integration

## 1.0.5

- Reset octo-controller input after changing dimensions
- Fix energy tranmission leaking energy

## 1.0.4

- Fix octo-controller seat desync after reloading world
- Fix octo-controller losing seat when travelling to planets (Starlance)
