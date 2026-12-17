# Sable兼容

这些值只在安装有[Sable](https://github.com/ryanhcode/sable)时有意义。安装Valkyrien Skies时读取方式相同。

---

## 获取器

| 获取器 | 输出 | 描述 |
| ------ | ---- | ---- |
| `ship` | Ship | 目标方块所在的飞船。若目标不在飞船上，则视作一艘静止于目标处、沿世界坐标轴的飞船。需要文本时读作飞船名称。 |

`ship`也可在[`on_phys_tick`](executors.md#推进器--陀螺仪)中运行，此时读取的是该物理步中的飞船。

---

## 飞船映射器

获取自：`ship`

速度单位为格每秒，转动单位为弧度每秒。质量以一个普通方块为1。

| 映射器 | 输出 | 描述 |
| ------ | ---- | ---- |
| `name` | String | 飞船的显示名称。未命名或不在飞船上返回`""`。 |
| `id` | String | 飞船的UUID字符串。不在飞船上返回`""`。 |
| `bounding_box` | Vec Box | 飞船沿自身坐标轴的尺寸，单位为格。不会因飞船旋转而变。不在飞船上返回零。 |
| `pos` | Vec Pos | 飞船在世界中的位置。不在飞船上返回目标方块的中心。 |
| `world_vel` | Vec Dir | 飞船质心沿世界坐标轴的移动速度。不在飞船上返回零。 |
| `local_vel` | Vec Dir | 沿飞船自身坐标轴的`world_vel`。 |
| `ang_vel` | Vec Dir | 飞船绕世界坐标轴的转动速度。不在飞船上返回零。 |
| `local_ang_vel` | Vec Dir | 绕飞船自身坐标轴的`ang_vel`。 |
| `com` | Vec Pos | 飞船的质心，位于其自身方块空间中。不在飞船上返回目标方块的中心。 |
| `mass` | Double | 飞船的质量。不在飞船上返回`0`。 |
| `dir_to_local <方向>` | Vec Dir | 将方向从世界坐标轴转到飞船坐标轴，长度不变。 |
| `dir_to_world <方向>` | Vec Dir | 将方向从飞船坐标轴转到世界坐标轴，长度不变。 |
| `pos_to_local <坐标>` | Vec Pos | 将世界坐标移入飞船的方块空间。 |
| `pos_to_world <坐标>` | Vec Pos | 将飞船方块空间中的坐标移入世界。 |

在`on_phys_tick`中，除`name`、`id`和`bounding_box`外的映射器每个物理步都会重新读取。

---

## 示例

检验方块是否在飞船上：

```
if ship id == "" set_redstone 0 else set_redstone 15
```

根据向上运动与否设置红石信号：

```
if ship world_vel y > 0 set_redstone 15
```

检验飞船上方的指向：

```
if ship dir_to_world 0 1 0 y < 0 set_redstone 15
```

飞船足够大时激活：

```
if ship bounding_box volume > 1000 set_redstone 15
```

悬停：下沉时喷射：

```
on_phys_tick command(if ship local_vel y > 0 thrust 0 else thrust 1)
```
