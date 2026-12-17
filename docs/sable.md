# Sable Integration

These values become meaningful when [Sable](https://github.com/ryanhcode/sable) is present. They read the same with Valkyrien Skies.

---

## Getter

| Getter | Output | Description |
|--------|--------|-------------|
| `ship` | Ship | The ship the target block is on. If the target is not on a ship, it reads as a ship standing still at the target, along the world's axes. Where text is wanted, it reads as the ship's name. |

`ship` can also run inside [`on_phys_tick`](executors.md#thruster--gyroscope). There, it reads the ship as it is in that physics step.

---

## Ship Mappers

Produced by: `ship`

Speeds are in blocks per second and turning in radians per second. Mass counts a plain block as 1.

| Mapper | Output | Description |
|--------|--------|-------------|
| `name` | String | The ship's display name. Returns `""` if unnamed or not on a ship. |
| `id` | String | The ship's UUID as a string. Returns `""` if not on a ship. |
| `bounding_box` | Vec Box | The ship's size in blocks along its own axes. Does not change as the ship turns. Returns zero if not on a ship. |
| `pos` | Vec Pos | The ship's position in the world. Returns the target block's centre if not on a ship. |
| `world_vel` | Vec Dir | How fast the ship's centre of mass moves, along the world's axes. Returns zero if not on a ship. |
| `local_vel` | Vec Dir | `world_vel` along the ship's own axes. |
| `ang_vel` | Vec Dir | How fast the ship turns, about the world's axes. Returns zero if not on a ship. |
| `local_ang_vel` | Vec Dir | `ang_vel` about the ship's own axes. |
| `com` | Vec Pos | The ship's centre of mass, in its own block space. Returns the target block's centre if not on a ship. |
| `mass` | Double | The ship's mass. Returns `0` if not on a ship. |
| `dir_to_local <direction>` | Vec Dir | Turns a direction from the world's axes to the ship's, keeping its length. |
| `dir_to_world <direction>` | Vec Dir | Turns a direction from the ship's axes to the world's, keeping its length. |
| `pos_to_local <position>` | Vec Pos | Moves a world position into the ship's block space. |
| `pos_to_world <position>` | Vec Pos | Moves a position in the ship's block space into the world. |

Everything but `name`, `id` and `bounding_box` is read fresh in every physics step inside `on_phys_tick`.

---

## Examples

Check if the block is on a ship:

```
if ship id == "" set_redstone 0 else set_redstone 15
```

Set redstone based on upward motion:

```
if ship world_vel y > 0 set_redstone 15
```

Check which way the ship's up is pointing:

```
if ship dir_to_world 0 1 0 y < 0 set_redstone 15
```

Activate when the ship is large:

```
if ship bounding_box volume > 1000 set_redstone 15
```

Hover: thrust while sinking:

```
on_phys_tick command(if ship local_vel y > 0 thrust 0 else thrust 1)
```
