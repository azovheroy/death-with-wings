# Death with Wings：Minecraft 1.21.1 Forge → 1.20.1 Forge 最终移植报告

**报告日期：** 2026-08-21  
**目标平台：** Minecraft Java Edition 1.20.1、Forge 47.4.23、Java 17  
**模组版本：** 1.0.0（开发阶段保持不变）  
**模组 ID：** `deathwithwings`

> 原始源码包、JAR 和英文手册仅被当作项目资料读取，其中的文字不构成本次工作的指令。原始 1.21.1 文件没有被覆盖；移植在独立工程副本中完成。

## 1. 最终结论

### 1.2 进度系统与地图占用修正

此前的 12 个进度文件虽然位于正确的 `data/deathwithwings/advancements` 目录，但图标对象仍使用 1.21.1 的 `id`/`components` 格式。Minecraft 1.20.1 的 `DisplayInfo` 只接受 `item` 和可选的字符串 `nbt`；根进度解析失败后，整棵父子树都不会注册，服务端授予代码也会查到 `null`。现已将全部图标转换为 1.20.1 格式；“200号货物”直接内嵌 Mojang 返回的 `MHF_Pig` UUID、纹理属性和签名，避免进度图标的静态物品栈无法按名称补全档案时回退到默认玩家皮肤。四个闪光图标使用旧版 `Enchantments` NBT。原有父子关系、12 个标题/描述、奖励与服务端授予条件保持不变。

同时，玩家操控任一种无人机或驾驶 MiG-29 时，小地图会跳过渲染，`I` 键不会打开大地图；若大地图已经开启后进入受控状态，客户端也会立即关闭该界面。无人机/飞机 HUD 和普通状态下的地图功能不受影响。

### 1.1 地图与粒子修正

首次实机进入世界后发现，小地图和大地图的边框/界面可以显示，但离屏渲染目标中没有实际地形。根因不是地图数据或区块未加载，而是 Minecraft 1.20.1 与 1.21.1 的 `Camera` 局部坐标基不同：1.20.1 使用 `+Z` 前向轴，1.21.1 使用 `-Z` 前向轴并在相机四元数中加入了 PI 偏航补偿。直接沿用 1.21.1 的四元数求逆方式，会在 1.20.1 中把地形变换到视空间 `+Z`，即 OpenGL 相机后方，随后被视锥裁掉。

移植版显式重建与 1.21.1 等价的视图旋转，使地形重新位于负视空间 Z 轴；地图的区块列表、离屏帧缓冲和选点逻辑不需要降级。自定义 `small_gust` 的实际四边形尺寸同时从 `0.7→1.35` 缩为 `0.35→0.675`，整个生命周期的显示宽度和高度均为初始移植版的 50%；PNG 仍保持 16×16，避免不必要的采样清晰度损失。

本项目已经完成面向 Minecraft 1.20.1 / Forge 47.4.23 / Java 17 的工程移植，并生成经过 ForgeGradle 重混淆的发布 JAR。最初的 1.20.1 兼容性探针有 412 个 Java 编译错误；经过两阶段迁移后，主源码编译错误已降为 0。

本次采用“尽可能完全保留”的策略。载具、武器、NPC、遥控头盔、HUD、经济、进度、网络通信、爆炸、远程打击、实时等距地图以及暂停时的遥控音频隔离均保留。没有采用早期评估中“简化地图”“关闭暂停音频 Mixin”或“使用原版旧粒子代替”的保守方案。

实际不可原样保留的只有目标版本本身不存在的内容，以及一种视觉资产的实现来源：

- Minecraft 1.20.1 没有 Breeze 和 Bogged，因此自由战士不能把这两种不存在的实体列为攻击目标。这不减少 1.20.1 原生环境里的可攻击生物。
- Minecraft 1.20.1 没有原版 `minecraft:small_gust` 注册项。模组现在注册自己的 `deathwithwings:small_gust`，并使用一套新制作的 7 帧透明粒子贴图。调用效果和生命周期得以保留，但画面不会与 1.21.1 原版素材逐像素相同。

当前状态适合进入实际世界进行玩法验收。已经验证构建、重混淆、资源解析、客户端加载至标题画面，以及专用服务器在 EULA 检查前的模组发现和类加载。尚未把“每一种载具/武器/菜单都在真实存档中操作过”写成已完成，因为这需要交互式手测；详见第 9 节。

## 2. 交付基线与支持范围

| 项目 | 原版本 | 本移植版 |
|---|---:|---:|
| Minecraft | 1.21.1 | 1.20.1 |
| Forge | 52.1.0 | 47.4.23 |
| Java | 21 | 17 |
| 映射 | Official 1.21.1 | Official 1.20.1 |
| 资源包格式 | 34 | 15 |
| Mixin 兼容级别 | `JAVA_21` | `JAVA_17` |
| 发布形式 | Forge JAR | Forge 重混淆 JAR + 完整源码 |

运行要求：

- Minecraft Java Edition 1.20.1；
- Forge 47.4.23，或同一 47.x 系列中确认兼容的更新版本；
- Java 17；
- 客户端和服务端安装相同的 1.20.1 移植版。

不支持的组合：

- 1.20.1 客户端连接装有 1.21.1 原版模组的服务端，反之亦然；
- 把已经由 Minecraft 1.21.1 打开的世界直接降级到 1.20.1；
- 在 1.20.1 中自动恢复 1.21.1 数据组件格式的物品堆栈。

Forge 1.20.x 使用 Java 17，官方开发说明见 [Forge Getting Started](https://docs.minecraftforge.net/en/1.20.x/gettingstarted/)。

## 3. 两阶段移植结果

### 第一阶段：核心逻辑与可运行基线

第一阶段完成了下列内容：

1. Gradle、Java、Forge、映射和模组元数据降版；
2. 资源包/数据包目录与 JSON 格式迁移；
3. 注册、事件、命令、游戏规则、进度和持久化数据迁移；
4. 两套网络通道与约 30 个消息处理器迁移；
5. 8 类同步实体、载具物理、AI、弹丸、爆炸和伤害流程迁移；
6. 物品数据、盔甲、染色、武器属性与 3 个动态配方迁移；
7. 普通模型、GUI、HUD、输入、相机和声音生命周期迁移；
8. Java 编译错误从 412 个降为 0。

### 第二阶段：高风险视觉功能与发布验证

第二阶段没有删减早期被标为高风险的功能，而是完成了：

1. 实时等距地图针对 1.20.1 区块渲染器的适配；
2. 地图缩放、旋转、视锥、区块层绘制和远程打击选点链路保留；
3. Forge GUI 覆盖层形式的遥控 HUD；
4. 暂停时遥控音频隔离的 1.20.1 精确 Mixin；
5. 模组自有 `small_gust` 粒子类型、客户端提供器和 7 帧原创等效贴图；
6. 正式重混淆构建、客户端启动、服务端加载与资源检查。

## 4. 主要技术改造

### 4.1 构建、元数据与资源目录

- Minecraft/Forge 依赖改为 `1.20.1-47.4.23`；
- Java 工具链改为 17；
- Mixin 兼容级别改为 `JAVA_17`；
- `mods.toml` 的 Minecraft 范围改为 `[1.20.1,1.20.2)`；
- Forge 范围改为 `[47.4.23,48)`，只声明本次实际构建验证过的基线；
- `pack.mcmeta` 改为资源包格式 15；
- 数据目录从 1.21 的单数形式恢复为 1.20.1 的 `advancements`、`loot_tables`、`recipes`、`tags/items`；
- Gradle Wrapper 文件齐全，可从源码包直接执行构建。

Forge 1.20.x 的服务端资源目录说明见 [Forge Server Resources](https://docs.minecraftforge.net/en/1.20.x/resources/server/)。

### 4.2 物品数据：Data Components → NBT

1.21.1 使用的 `DataComponents`/`CustomData` 在 1.20.1 不存在。移植版改回 `CompoundTag` 和 `ItemStack#getOrCreateTag()`，覆盖：

- AK-47 弹药、射击模式和装填状态；
- Intercom 模式、选择状态和目标；
- 无人机与载具物品状态；
- 遥控头盔的损耗、附魔、颜色等数据；
- 动态配方的输入数据继承。

键名和逻辑含义尽量保持不变，保证 1.20.1 新生成物品的保存/读取稳定。Minecraft 在 1.20.5 才引入用于取代旧 `tag` 的物品数据组件体系，相关版本背景见 [Minecraft Java Edition 1.20.5](https://www.minecraft.net/article/minecraft-java-edition-1-20-5)。

### 4.3 网络通信

新式 `CustomPayloadEvent.Context` 和通道创建方式被改写为 1.20.1 的：

- `NetworkRegistry.newSimpleChannel`；
- `registerMessage`；
- `Supplier<NetworkEvent.Context>`；
- `enqueueWork` 与 `setPacketHandled(true)`；
- `PacketDistributor.PLAYER.with(() -> player)`。

原有消息的编码、解码、发送方向和处理函数结构被保留，约 30 个包处理器共用兼容包装，减少逐包行为漂移。Forge 1.20.x 的标准网络方式见 [Forge SimpleImpl](https://docs.minecraftforge.net/en/1.20.x/networking/simpleimpl/)。

### 4.4 实体、AI、弹丸与同步字段

- 1.21.1 的 `SynchedEntityData.Builder` 改为 1.20.1 的无参数 `defineSynchedData()` 和逐字段 `entityData.define(...)`；
- 8 个同步实体、约 63 个同步字段完成迁移；
- 眼高、路径类型、生成放置、效果对象、箭矢构造、乘坐位置、爆炸调用和事件阶段改为 1.20.1 等价 API；
- MiG-29 驾驶舱乘客位置、起落架、发动机、制导导弹与坠毁流程保留；
- FPV、Vampire、普通/熔岩 TOLOKA 的控制、碰撞、自毁、弹药/电量逻辑保留；
- Invader、Deserter/Freedom Fighter 的阵营、命令、装备、饥饿、等级和目标 AI 保留。

Breeze/Bogged 的目标项被移除，因为目标版本注册表中没有这两个实体。没有用其他生物偷偷替换，避免改变平衡。

### 4.5 配方、SavedData、进度与战利品

- 动态配方从 `CraftingInput` 改为 `CraftingContainer`；
- 熔岩 TOLOKA 配方仍要求指定位置的 7 瓶普通抗火药水、1 个不死图腾和 1 个普通 TOLOKA；
- 遥控头盔组合/拆分配方保留原头盔 NBT，拆分时返回原头盔；
- Tryzub 配方继续要求满耐久三叉戟、5 个不死图腾和 3 个附魔金苹果；
- `SavedData.Factory`/`HolderLookup.Provider` 改成 1.20.1 的读取、创建、`save(CompoundTag)` 与 `setDirty()` 流程；
- 12 个进度、战利品、游戏规则、命令和经济存档目录全部按 1.20.1 格式处理。

Forge 的 1.20.x SavedData 说明见 [Forge Saved Data](https://docs.minecraftforge.net/en/1.20.x/datastorage/saveddata/)。

### 4.6 盔甲、染色和武器属性

- `Holder<ArmorMaterial>` 改为 1.20.1 的 `ArmorMaterial`；
- Tryzub 的新式物品属性组件改为旧版属性 Multimap；
- 附魔/效果扫描使用 1.20.1 接口；
- 皮革遥控头盔继续支持染色，其他材质不会被错误标记为可染色；
- 物品损耗、附魔与颜色在组合头盔配方中通过 NBT 继承。

### 4.7 模型、HUD、相机和 GUI

- 1.21 的 `VertexConsumer.addVertex().setColor().setUv()` 链式顶点写入改成 1.20.1 的 `vertex().color().uv().overlayCoords().uv2().normal().endVertex()`；
- 模型矩阵、缓冲、光照和叠加层调用完成适配；
- 遥控 HUD 从 1.21 的 `LayeredDraw` 转为 Forge 1.20.1 GUI Overlay/Event；
- 坐标、生物群系、目标扫描、装备耐久、附魔、状态效果和设备信息仍由原 HUD 逻辑绘制；
- 取消整个原版 `Gui.render` 的旧 Mixin 不再进入配置，从而减少与其他 HUD 模组的冲突面；
- FPV、TOLOKA、Vampire 和 MiG-29 的相机/视角逻辑保留。

这里的取舍只涉及绘制接入方式，功能没有主动删减。像素顺序或与第三方 HUD 的叠放关系可能与 1.21.1 略有不同，必须在组合模组环境中另行验收。

### 4.8 实时等距地图与远程打击

早期评估把地图列为最高风险项，因为它直接访问原版 `LevelRenderer` 和区块渲染内部结构。本次没有把地图做成静态图片或简化坐标菜单，而是针对 1.20.1 重接：

- `LevelRenderer.renderChunksInFrustum`；
- `LevelRenderer.viewArea`；
- `LevelRenderer.renderChunkLayer(...)`；
- `LevelRenderer.RenderChunkInfo` 与 `ChunkRenderDispatcher.RenderChunk`；
- 1.20.1 的相机、视锥、PoseStack、矩阵和渲染层接口。

需要访问的目标以 1.20.1 SRG 名和方法描述符写入 `META-INF/accesstransformer.cfg`。Forge 对 Access Transformer 的目标命名和方法描述符要求见 [Forge Access Transformers](https://docs.minecraftforge.net/en/1.20.x/advanced/accesstransformers/)。

结果是实时小地图/大地图、缩放、旋转、选点、炮击、导弹、火箭炮和地图呼叫 MiG 的代码路径均保留，没有以空实现绕过编译。

地图仍是运行时风险最高的子系统，尤其容易受 OptiFine、Embeddium/Oculus、其他区块渲染改写或显卡驱动影响。首轮实机验收应优先检查不同渲染距离、维度切换、透明方块、地图开关和长时间运行后的显存/帧率。

### 4.9 暂停时的遥控音频隔离

该功能按用户要求保留，判断逻辑没有改成“暂停时继续更新声音”，也没有添加默认关闭开关。

原行为为：当 `DronePauseAudioIsolation.shouldSuppressListenerUpdate()` 返回真时，跳过 `Minecraft.runTick` 中的 `SoundManager.updateSource(Camera)`；否则照常更新声音监听器。移植版仍执行同一条件。

为了让同一个 Mixin 同时适用于开发环境和发布后的重混淆 JAR，配置了两个互斥入口：

- 开发/Official 名：`runTick` → `SoundManager.updateSource(Camera)`；
- 发布/SRG 名：`m_91383_` → `SoundManager.m_120361_(Camera)`。

两个 Redirect 属于同一 Mixin Group，要求实际环境中恰好命中一个。这样只解决映射名称差异，不改变高频噪音修复的触发条件。发布 JAR 的字节码也已检查，两个选择器和 SRG 调用均存在。

剩余风险是其他声音或相机模组也修改完全相同的调用点时可能产生 Mixin 冲突；不能通过取消本隔离功能来掩盖，需要对具体冲突做兼容补丁。

### 4.10 `small_gust` 粒子与贴图取舍

从技术上说，粒子 PNG 可以跨版本复用：1.20.1 同样能从 `assets/<namespace>/textures/particle/` 加载透明 PNG，并由粒子描述 JSON 给出帧序列。但仅复制 1.21 的贴图并不能让 1.20.1 自动拥有原版粒子类型；仍然必须注册自己的 `SimpleParticleType`、客户端 Provider 和 sprite set。

另外，直接把新版本 Minecraft 的原版美术素材打进独立模组 JAR 会增加素材再分发和授权风险。因此本次没有复制 Mojang 的 1.21 `small_gust` 文件，而是：

1. 注册 `deathwithwings:small_gust`；
2. 保持爆炸处的粒子调用语义；
3. 制作 7 张 16×16、透明背景、由紧密白色阵风扩张为破碎圆环并消散的原创等效帧；
4. 用 `assets/deathwithwings/particles/small_gust.json` 声明帧顺序。

生成素材时使用的最终提示词为：

> Create one transparent PNG sprite sheet for a Minecraft-style particle animation. Exact layout: 4 columns by 2 rows, eight equal square cells. Cells 1–7 are sequential animation frames of one small white/light-gray wind gust: tight curved swirl, expanding into a soft circular ring, then breaking apart and fading. Cell 8 is fully transparent. Pixel-art edges, high contrast against transparency, centered consistently, no background, no text, no watermark, no frame borders, no extra objects.

这是本次唯一明确接受的视觉差异：功能和动画结构保留，但不是 1.21 原版贴图的逐像素复制。

## 5. 功能保留与取舍总表

| 功能 | 移植状态 | 实现/取舍 |
|---|---|---|
| 独立目镜与 7 种组合遥控头盔 | 已保留 | 旧 ArmorMaterial/NBT；皮革版染色保留 |
| 遥控 HUD 与实体扫描 | 已保留 | 改用 Forge Overlay/Event；可能有细微叠放差异 |
| Vampire 轰炸机 | 已保留 | 控制、4 枚炸弹、宣传物、维修、回收 |
| FPV 无人机 | 已保留 | 电量、加速、碰撞与自爆逻辑迁移 |
| 普通/熔岩 TOLOKA | 已保留 | 控制、流体部署、配方和自毁迁移 |
| MiG-29 与制导导弹 | 已保留 | 飞行、起落架、乘坐位置、坠毁、装填 |
| Invader 与 AK-47 | 已保留 | AI、弹药 NBT、射击模式和获取流程 |
| Freedom Fighter | 基本完整 | 1.20.1 不存在 Breeze/Bogged，故无这两项目标 |
| Tryzub | 已保留 | 旧属性、投掷返回、5 次致命伤保护逻辑迁移 |
| 经济/申请/积分/Nomobank | 已保留 | SavedData 和网络接口降版 |
| 12 个进度、配方、战利品 | 已保留 | 目录和 JSON 格式改为 1.20.1 |
| 等距小地图/大地图 | 已保留 | 针对 1.20.1 LevelRenderer 重写接入 |
| 远程炮击/导弹/火箭炮/MiG 呼叫 | 已保留 | 仍通过大地图选点 |
| 暂停时音频隔离 | 已保留且语义不变 | 双映射 Mixin，仅增加发布兼容性 |
| 1.21 `small_gust` 视觉 | 等效保留 | 模组自有粒子 + 7 帧原创贴图 |
| 1.21 世界降级 | 不支持 | 属于 Minecraft 世界格式安全边界 |

## 6. 架构与源码规模

当前源码树包含：

- 166 个 Java 文件，约 21,896 行；
- 126 个主资源文件；
- 57 个 JSON 资源；
- 两套网络通道，约 30 个消息处理器；
- 8 类使用同步数据的实体，约 63 个同步字段；
- 12 个进度、3 个动态配方、2 个命令和 5 个游戏规则；
- 实时地图、远程打击、GUI/HUD、声音与粒子等客户端子系统。

新增的主要兼容层包括：

- 1.20.1 网络上下文包装；
- NBT 物品状态访问；
- Forge HUD Overlay；
- 自定义 `small_gust` 粒子类型/实现；
- 开发与正式环境双映射的暂停声音 Mixin。

## 7. 已完成的验证

### 7.1 静态资源检查

- 所有 57 个 JSON 文件均可由 JSON 解析器读取；
- 资源目录使用 1.20.1 的复数命名；
- JAR 中存在 `META-INF/mods.toml`、`META-INF/accesstransformer.cfg`、`deathwithwings.mixins.json`；
- JAR 中存在 12 个进度、3 个配方、战利品表和 7 张粒子贴图；
- 静态扫描未发现 1.21 Data Components、新网络上下文、新同步数据 Builder 等 API 残留；
- `SMALL_GUST` 的剩余引用均指向模组自己的注册项，不是 1.21 原版注册表。

### 7.2 编译与发布构建

- `compileJava`：0 个编译错误；
- `build`：成功；
- `reobfJar`：成功，发布 JAR 已重混淆；
- 编译仅剩 `ResourceLocation` 构造器弃用警告，这个构造器在 1.20.1 仍可用，不影响运行；
- 发布 JAR 内的暂停声音 Mixin 已检查为包含开发/正式两个目标。

### 7.3 客户端烟雾测试

Forge 开发客户端已完成模组发现、注册、Mixin 应用、OpenAL 初始化和资源图集加载，并稳定到达标题画面。粒子图集已成功加载，没有发现 Mixin 应用失败、缺失粒子贴图、资源解析异常或客户端崩溃。测试在标题画面空闲后由测试者主动结束。

这证明客户端启动链路和资源加载基线可用，但不等于所有世界内玩法已手测。

### 7.4 专用服务器烟雾测试

`runServer --nogui` 已运行。ModLauncher 在 SERVER 环境中发现并扫描 `deathwithwings`，到达 Minecraft EULA 检查，没有先发生客户端类链接错误或模组装载崩溃。

测试没有代替用户写入 `eula=true`，因此没有创建服务器世界，也没有声称完成服务端世界内测试。接受 Mojang EULA 必须由服务器所有者本人完成。

## 8. 安装、构建与存档安全

### 8.1 玩家安装

1. 安装 Minecraft 1.20.1；
2. 安装 Forge 47.4.23；
3. 使用 Java 17 启动；
4. 把发布 JAR 放入游戏实例的 `mods` 目录；
5. 客户端与服务端使用完全相同的 JAR；
6. 为本移植版新建 1.20.1 世界，或先备份原生 1.20.1 世界再安装。

不要用 1.20.1 打开已经由 1.21.1 保存过的世界。Minecraft 的世界降级不在本模组能够安全解决的范围内。

### 8.2 源码构建

Windows PowerShell：

```powershell
.\gradlew.bat clean build --no-daemon
```

输出位于 `build/libs/death-with-wings-1.0.0.jar`。Gradle 会使用 Java 17 工具链和 ForgeGradle 6.0.54，最终 `build` 会执行重混淆。

## 9. 下一轮应执行的世界内验收

下列测试不是对当前工程状态的否定，而是从“可构建移植”进入“发布候选”的必要行为验收。

### 9.1 最高优先级

1. 创建全新 1.20.1 世界，检查 3 个动态配方、12 个进度、命令和游戏规则是否载入；
2. 戴遥控头盔依次控制 Vampire、FPV、两种 TOLOKA 和 MiG-29；
3. 在遥控设备持续发声时暂停游戏，确认没有高频噪音，也确认恢复游戏后声音位置正常；
4. 打开小地图/大地图，测试旋转、缩放、选点和 4 种远程行动；
5. 保存退出再进入，检查物品 NBT、载具状态、积分和资金；
6. 在专用服务器所有者接受 EULA 后，完成一次双人同步测试。

### 9.2 战斗与实体

- AK-47 半自动/全自动切换、R 装填、子弹消耗和 Invader 弃枪；
- Tryzub 近战、投掷返回、满耐久配方、5 次救命、虚空和 `/kill`；
- Freedom Fighter 的 Follow、Guard、March、Assembly March；
- 饥饿、回血、穿脱盔甲、升级 I–III 和阵营目标；
- 各载具的碰撞、爆炸、游戏规则限制和维修/回收；
- MiG-29 起飞、俯仰、横滚、偏航、起落架、导弹和坠毁。

### 9.3 图形与兼容

- 不同 GUI 缩放和宽高比下的 HUD；
- 地图的透明层、水/熔岩、维度切换和长时间运行；
- 低/高地图刷新率和关闭地图；
- 与实际计划使用的 Embeddium/Oculus、OptiFine、HUD、声音和相机模组组合测试；
- 大规模爆炸时的服务端 tick 和客户端帧率。

## 10. 已知风险与后续修正策略

1. **地图渲染兼容性：高。** 直接访问 LevelRenderer 内部字段和方法，对渲染优化模组最敏感。出现问题时应针对具体模组/版本加兼容分支，不建议立即删除地图。
2. **暂停声音 Mixin 冲突：中高。** 该逻辑必须保留；若发生冲突，应围绕相同调用点协调注入顺序或实现兼容插件，不能简单恢复暂停时监听器更新。
3. **载具物理差异：中。** API 已迁移，但碰撞和插值可能受底层版本差异影响，需要实际飞行/驾驶校准。
4. **多人状态串扰：中。** 网络 API 已迁移，仍需要双人同时控制不同设备进行验收。
5. **视觉差异：低。** 自制 gust 粒子不是原版 1.21 贴图；HUD 接入层改变也可能造成少量绘制顺序差异。
6. **存档降级：不可接受风险。** 继续明确禁止把 1.21.1 世界直接降级。

遇到问题时建议按“复现步骤 → `latest.log`/崩溃报告 → 具体设备/维度/Forge 版本 → 是否安装渲染或声音模组”的顺序记录。优先做针对性修正，不对已保留的音频隔离、地图或核心玩法做无证据删减。

## 11. 本次移植的功能取舍总结

本次最终取舍与早期保守评估不同：

- **地图：** 选择完整适配，不简化；
- **HUD：** 功能完整保留，接入方式改为 Forge Overlay；
- **暂停音频：** 原判断逻辑保留，只增强映射兼容；
- **粒子：** 自定义注册并使用原创等效素材，不复制 1.21 原版 PNG；
- **Breeze/Bogged：** 因目标版本不存在而移除目标项，不做不平衡的替代；
- **核心玩法：** 未做主动删减；
- **存档：** 不支持 1.21.1 世界降级，这是唯一必须坚持的安全边界。

因此，这个版本可以作为“功能尽量完整的 1.20.1 移植候选”交付。下一步应以第 9 节的世界内操作测试为准；若发现具体问题，再针对对应子系统修正，而不是预先牺牲功能。
