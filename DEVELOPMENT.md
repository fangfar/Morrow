# 开发、测试与发布

## 协作与分支

- 正式开发以公开 `fangfar/Morrow` 的最新 `origin/main` 为基线。新一项正式修改从该基线建立独立 `codex/` 分支；同一工作及其 PR 的后续修复继续使用该分支。合并后开始新工作时重新从最新基线建立分支。
- 新工作开始前检查 `git status --short --branch`、`git fetch origin`、`git branch -vv`、开放 PR 和基线提交；推送前再次核对状态、目标分支和待推送提交。同一工作继续修改时检查相关变化；同步失败如实报告。
- 分叉先比较，无分叉才用 `pull --ff-only`。保留用户未提交的修改，不用强制覆盖、`reset --hard` 或 `clean` 处理差异。PR 合并后检查是否还有独有工作，再按用户授权清理已完成的本地和远端分支；保留仍需使用的分支和工作树。
- 保留现有功能、包名、数据格式及正式签名；复用现有实现，只改请求范围，检查调用方、资源与测试。运行适用检查并审查差异，区分构建、业务回归、仪器测试与真实启动器验收。
- 可完成请求内的本地修改、检查和提交；App 改动推送、创建或更新 PR 需当前用户明确授权。纯开发文档可检查后独立提交、推送并提 PR。合并、正式公开发布、重写历史、删除或归档仓库分别需要明确授权；普通构建不触发这些操作。
- 提交使用已核验属于实际 GitHub 账号的匿名邮箱。交付说明基线、分支、提交、PR 与验证边界；交付 APK 另说明版本、来源、证书及校验值。
- 密钥、凭据、私人课表、设备备份和截图保存在仓库外；公开迁移只提交已审查文件，不合并或镜像推送私有历史。设备测试按“设备验证”备份数据、核对证书并使用隔离 QA 包与合成数据。
- README 和 App 内的软件说明面向用户，只介绍功能、下载、使用、隐私、反馈及必要许可信息；开发流程放在本文，版本更新说明放在 Releases，不新增重复状态台账。

## 正式与预研隔离

- 课表、任务、学习通基础作业、快递和 AI 已纳入正式开发范围。默认的修复、推送、打包请求针对正式线，授权范围沿用上文。
- 未开放的平台、界面试验和社交功能使用独立分支与 worktree。用 `git worktree list` 和 `git branch -avv` 核对实际位置，不依赖历史分支名。正式修复可同步到预研分支，日常分支不合入整条预研线。
- 预研分支仅按明确要求推送。开放功能需单独授权、整理差异、验收并通过 PR 合入。合入、正式签名和公开发布分别确认。
- 交付安装包前核对目录、工作区状态、来源提交和相对 `origin/main` 的差异。从已提交源码构建，注明正式或预览、分支和提交。正式包不从预研工作树构建，签名发布工作流只允许 `main`。

## 代码与测试入口

Android 源码位于 [cn.courselens](app/src/main/java/cn/courselens)，测试见 [JVM 与 Robolectric](app/src/test/java/cn/courselens)、[设备专项](app/src/androidTest/java/cn/courselens) 和 [纯 Java 业务回归](tests)。下表按改动定位入口，完整命令见[本地检查](#本地检查)。

| 改动 | 主要实现 | 相关测试 |
| --- | --- | --- |
| 主页面与返回 | `PrimaryPage`、`AppNavigation`、`SideNavigation`、`MainActivity`、`ParcelActivity` | `AppNavigationTest`、`SideNavigationTest`、`AiChatControlsTest` |
| 外观与动效 | `Appearance`、`SecondaryUi`、`Motion` | `ThemeMotionTest`、`MotionSystemTest`、`AccentAndProviderTest` |
| 课程、调课与周视图 | `Course`、`CourseAdjustment`、`CourseDisplay`、`ClassTimes`、`TimetableAxis` | `run_checks.py`、`TimetableAxisTest`、`TimetableOpenTest` |
| 考试记录与周内排布 | `ExamRecords`、`TimetableExams`、`TimetableWeek` | `ExamRecordsTest`、`TimetableExamsTest`、`TimetableExamTest`、`ManualExamAndControlsTest` |
| 多课表、编辑与清空 | `Timetables`、`TimetableStore`、`TimetableWrite` | `TimetableEditsTest`、`TimetableStoreTest`、`DataManagementTest` |
| 学校与网页来源 | `SchoolAccount`、`SchoolClient`、`WebCourseParser`、`WebTimetableSync` | `GenericWebCourseTest`、`WebTimetableSyncTest`、`TimetableSyncIntegrationTest` |
| 课表合并与写入 | `TimetableSnapshot`、`TimetableSync`、`TimetableSyncStore` | `TimetableSyncTest`、`TimetableSyncStoreTest`、`TimetableSyncIntegrationTest` |
| 聊天历史与长列表 | `AiHistory`、`AiChats`、`TaskList`、`TaskPage` | `AiHistoryTest`、`AiChatsTest`、`LongListChecks` |
| 聊天请求与回复 | `AiChats`、`AiTurn`、`DeepSeekClient` | `AiTurnTest`、`AiChatsTest`、`DeepSeekStreamTest`、`DeepSeekAssistantTest` |
| AI 供应商与操作确认 | `AiProviders`、`DeepSeekClient`、`DeepSeekPlan`、`AiModulePlan`、`JsonFields` | `AiProvidersTest`、`DeepSeekPlanTest`、`AiModulesIntegrationTest` |
| AI 任务与快递操作 | `AiModulePlan`、`AiTaskPlan`、`AiParcelPlan` | `AiModulePlanTest`、`AiModulesIntegrationTest`、`TaskMutationTest` |
| 任务列表与截止时间 | `TaskList`、`TaskDeadline`、`TaskPage` | `TaskListTest`、`TaskDeadlineTest`、`TaskPageDesignTest`、`TabStartupChecks`、`LongListChecks` |
| 任务编辑、删除与恢复 | `TaskPage`、`TaskChange` | `TaskChangeTest`、`TaskMutationTest`、`TaskPageDesignTest`、`DataManagementTest` |
| 学习通刷新与缓存 | `TaskRefresh`、`ChaoxingClient`、`ChaoxingCache`、`TaskMatches`、`AtomicStorage` | `TaskStorageTest`、`TaskRefreshTest`、`TaskMatchesTest`、`ChaoxingDeadlineTest` |
| 快递与桌面组件 | `ParcelRepository`、`ParcelDatabase`、`ParcelWidget`、`CourseWidget`、`WidgetSchedule` | `ParcelAndroidTest`、`WidgetScheduleTest`、真实启动器验收 |
| 备份与启动恢复 | `BackupCrypto`、`LocalBackup`、`AtomicStorage`、`MorrowApplication` | `LocalBackupTest`、`DataManagementTest` |

## 考试记录与课表

- 每份课表的 `aiExams` 保存手动考试记录，不自动查询或同步学校考试。`ExamRecords` 统一校验读取、AI 提议和备份导入。日期必填，时间可未知，保留旧记录缺省的 `end_time`。最多 500 条，达到上限仍可修改和删除。
- `TimetableExams` 按当前课表 ID 和原始记录复用快照。单条删除与全部清空先确认，写入前复核快照，失败尝试回退并提示结果。读取异常时保留原记录，课程仍可见，考试列表提示错误。用户仍可确认清空。
- `TimetableWeek` 按开学日和周次确定日期列，`TimetableAxis` 按作息定位卡片。时间未知的考试仅在日期标记和详情中展示，缺少结束时间时注明待定。考试和重叠课程分列，跨节次不插入课间行，课外考试保留边界空间。卡片保留实际时间和可换行名称。
- 切周同步调整网格高度。复用课表页面时核对考试和作息，重新挂载后完成 `WeekPager` 布局。隔离包 `aiOnly` 中的 `TimetableReturnChecks` 检查返回后的首次横滑，`manualExamOnly` 检查手动删除、取消与课程保留。

## AI 助手

### 配置与发送

- AI 页没有当前 API 配置时显示「前往配置」引导，普通聊天、临时聊天和已有历史均覆盖；发送时发现缺少配置也直接进入 API 配置页。返回聊天复用原页面、草稿与选区，配置保存后移除引导，删除最后一份配置后恢复引导。读取失败显示检查配置提示，保留原配置。`AiSetupGuideTest` 覆盖引导、保存返回、取消、删除后回显及读取失败；供应商加密存储与真实联网另行验收。
- `AiProviders` 使用 `ai_providers` 保存供应商配置与密钥，旧版 `deepseek_key` 仍可读。密钥不进入备份、日志、课表或对话。发送时，当前课表、有效单次调整、手动考试、任务、快递及最近对话发往所选 API，界面提示数据范围和费用。
- API 配置支持最多 20 份供应商配置，包含可编辑的名称、HTTPS 基础地址、模型、协议、推理能力与密码遮罩下的原密钥，可新增、选择、编辑及确认删除。配置和密钥整体使用 Android Keystore + AES-GCM 加密并原子保存；首次从原 DeepSeek 密钥构造默认配置，持久化后保留其他配置，删除旧 DeepSeek 配置同时移除旧密钥。请求开始时固定所选配置，禁止跟随 HTTP 重定向，不向其他供应商转发已有远端文件 ID。DeepSeek 附件保留 Files API；兼容接口采用压缩图片 data URL，受现有聊天容量上限约束。参照 [DeepSeek Chat Completions](https://api-docs.deepseek.com/api/create-chat-completion/) 和 [OpenAI Chat Completions](https://developers.openai.com/api/reference/resources/chat)。
- API 添加页提供 DeepSeek、通义千问、智谱 GLM、Kimi、豆包及硅基流动预设，并提供空白自定义配置；预设只填表，不自动保存、选择、发请求或改写已有密钥。豆包需填账号已开通的模型 ID，其余预填模型也可编辑。地址参照 [百炼](https://help.aliyun.com/zh/model-studio/compatibility-of-openai-with-dashscope)、[智谱](https://docs.bigmodel.cn/cn/guide/develop/openai/introduction)、[Kimi](https://platform.kimi.com/docs/api/overview)、[火山方舟](https://console.volcengine.com/ark/region:cn-beijing/docs/text-generation)、[硅基流动](https://docs.siliconflow.cn/docs/api/chat-completions-post)。兼容接口默认关闭推理强度参数，避免将供应商特有字段混用。各平台实际账号调用需单独验证。

### 聊天与附件

- AI 主页面返回直接退出。侧栏与底栏共用四项导航，侧栏还展示项目聊天、新聊天和设置。项目菜单进入项目列表与新建页。切换底栏保留聊天草稿、滚动和生成状态，从侧栏设置返回时恢复原聊天和选区。
- 临时聊天仅存内存，不读项目记忆、不写历史，切回普通聊天或结束进程后清除。普通聊天长按确认后可删除，保留项目记忆，最后一个聊天删除后补空聊天。
- `AiHistory` 初次打开只排版最近 32 条消息。向前翻阅时另显示一组最多 32 条的历史消息，保留当前回复与输入框，回到最新消息后释放旧控件。连续发送时按批次重建最近的对话视图。显示范围不影响本地记录和 `AiTurn` 的请求范围。
- `AiChats` 保存时复制可变 JSON 容器，附件字符串直接复用。正常情况下正文和推理内容一起保存，超出容量时尝试仅保存正文。
- 输入框随键盘展开工具区，切换保留草稿与选区。发送和停止共用按钮，取消后不执行工具建议。强度滑杆使用主题强调色并同步轮盘。加号菜单复用 `MotionOverlay`，提供拍照、照片、文件与强度入口，保留焦点、键盘与输入框行数，再次点击或收起键盘时关闭。不申请 `RECORD_AUDIO`。
- 用户消息使用主题气泡，助手正文无背景框，标题、加粗与等宽代码分层排版。流式和历史消息共用排版。对话可滚入顶部按钮和输入框后方，保留透明渐变与首尾阅读空间。向上阅读时不强制滚到末尾。
- 图片在发送时按所选协议处理。DeepSeek 文件上传失败可重试，按服务器返回的 `expires_at` 判断文件 ID 有效期，未返回时本地按 30 天估算。单图限 8 MB / 3200 万像素，文件读取限 10 MB。UTF-8 文本和 DOCX 最多提取 64000 字，PDF 最多渲染 4 页，每次最多选择 4 个附件或页面，独立于 2000 字输入框。
- 设置直接提供 API 配置、项目记忆和数据说明。手机信息与相机权限在设置 → 权限管理。拍照使用 CameraX 1.4.2（兼容当前 compileSdk 34）的应用内底部取景面板，按需请求相机权限；取景不显示操作提示，PreviewView 提供双指缩放和轻点对焦，支持前后镜头切换。离开应用或关闭面板释放相机；照片只存私有缓存，读取后清理。附件显示缩略图，点开可在应用内缩放、拖动与双击还原。真实相机需手机验收。参见 [CameraX 架构](https://developer.android.com/media/camera/camerax/architecture)。

### 上下文与操作

- `AiTurn` 负责单次请求的消息范围、回复校验和建议操作。只有校验未通过时才追加一次纠正请求，纠正消息不写入聊天记录。网络错误直接返回，取消后丢弃迟到的建议。`AiTurnTest` 通过模拟响应验证这些行为，不联网。
- `MainActivity` 负责更新界面与确认操作。聊天请求和确认窗口共用 `AiTurn.Baseline`，包含 `TimetableSnapshot`、原始考试记录和仅用于本机校验的学习通缓存引用。完成回调核对请求和聊天页面，执行建议前再次检查课表与考试数据。`TimetableStore` 通过 `TimetableSnapshot.matchesStored` 核对页面内容和本地记录，避免旧页面确认操作时覆盖其他入口的编辑。

- 普通对话使用流式文本，应用变更通过工具调用单独解析和确认；DeepSeek 强度分别对应关闭思考与 low/high/max，兼容协议仅在配置声明支持时传递 none/low/medium/high。聊天、项目和项目记忆保存在私有 `ai_chats` 偏好中，跨重启保留；每次请求使用最近32条消息及当前项目记忆，并由设备时钟即时提供日期、时间、星期、时区与偏移量。手机上下文另含机型、Android 版本、电量；日历与通知分别启用并取得系统授权后才在发送时读取，日历范围为昨天起未来 30 天 / 最多 100 条，通知仅当前最多 20 条且屏蔽验证码正文。独立 AI 通知监听器不复用或改变快递监听行为。MediaProjection 屏幕共享每次由系统授权，使用前台服务、持续通知和停止入口；只在内存保存最近外部画面，返回 Morrow 时暂停更新，发送问题时上传该快照并附捕获时间，停止共享清空帧，不自动重启或持久化投屏令牌。项目记忆可编辑、清空，模型可按用户授权自主追加、去重、替换和清空项目记忆，显示保存状态并提供一次撤销；写入前比较项目及记忆快照，临时聊天不保存长期记忆，凭据和验证码不得自动记忆。网络响应与工具参数仍在本机校验，不直接执行模型返回的文本。
- `AiModulePlan` 按操作类型解析建议。`AiTaskPlan` 只向新请求提供手动任务及可见课程的任务，预览与写入使用同一份校验结果。平台任务在确认前和写入缓存前核对账号，只修改本机记录，不向学习通提交作业。`AiParcelPlan` 在数据库事务内检查原快递快照，复用 `ParcelRepository` 保存和删除。目标已变化时拒绝写入。
- 用户确认后，`AiChats.Destination` 记录原项目和聊天。任务与快递的异步结果写回原聊天，不切换当前选择。原聊天已删除或临时聊天已关闭时丢弃回执。操作成功与否以任务缓存或快递数据库的写入结果为准。
- 缺少手机读取授权时直接请求系统日历、通知或屏幕共享权限，返回后继续原问题，不跳转 Morrow 权限页。手机操作经确认后使用原生 Intent 打开已安装应用、设置、拨号器、闹钟、计时器，或调整媒体音量；不直接拨出电话，闹钟与计时器保留系统确认界面，不支持任意第三方界面点击，不让模型接触密码或密钥。
- 每次最多提出一个操作。课程与考试变更先展示并确认，检查字段、节次、日期和当前课表快照，保存失败尝试恢复。修改或删除课程可能使单次调整失效时须提示。不能将自然语言回答或尚未确认的建议视为已执行。
- 相关测试包括 `DeepSeekPlanTest`、`DeepSeekAssistantTest`、`AiModulePlanTest`、`AiModulesIntegrationTest` 和导航测试。实际供应商请求、设备密钥加密和键盘交互另行验收。

## 本地加密备份

- 设置 → 数据管理使用系统文件选择器导出 / 导入 `.morrow` 文件；不申请存储权限，不上传服务器。`BackupCrypto` 使用 PBKDF2-HMAC-SHA256（600000 次、随机 16 字节盐）派生 AES-256-GCM 密钥，随机 12 字节 IV，认证格式头；文件及数据 schema 均为 1，拒绝未知版本、错误参数、认证失败和超过 32 MiB 的文件。密码至少 8 位且二次确认，不持久保存用户密码。
- `LocalBackup` 显式列出可导出的偏好键，沿用课表、调整、考试、账号隔离任务缓存和 Room 快递记录格式，包括删除历史与通知去重。包含主题、强调色、更新开关及快递设置；不包含学校 / 学习通凭据、API 配置、聊天、网页会话、系统授权或桌面绑定。已有凭据不被恢复覆盖；其他设备上的学习通缓存需登录相同账号后查看。
- 导入先在后台解密并复用业务解析器校验完整内容，再明确确认覆盖。确认后用随机本机秘密重新加密待恢复数据，该秘密复用 `DeepSeekKey` 的 Keystore 包装，放入独立偏好；关闭进程，用户重新打开时执行。`MorrowApplication.onCreate` 在业务组件与后台任务初始化前等待恢复线程；WorkManager 复用官方按需初始化方式，移除自动初始化器并提供默认 Configuration，避免旧页面 / 请求回写；普通启动没有待恢复文件时只检查文件存在性。
- 写入前用 AtomicFile 保存加密的完整回退日志，数据库写入使用 Room 事务。失败立即回退；进程中断后先依据日志回退，完成前不启动业务组件。日志与待恢复文件均在 noBackupFilesDir，不提交、不通过系统备份。若存储持续失败而不能回退，保留日志并阻止业务启动，释放空间后重试，不能清空应用数据。成功或回退后重排提醒、取消旧通知并刷新小组件。
- 待恢复文件或回退日志仍在时，禁止再次准备恢复，以免替换原密钥。写入回退日志失败时取消本次导入。启动时只要有日志，就优先回退，回退再次中断仍保留日志。完成后先清除待恢复文件，再清除回退日志，防止重复导入。
- 回归为 `LocalBackupTest`，涵盖密文往返、随机化、密码错误、篡改、截断、未知版本、路径边界、敏感配置排除、多课表、任务和删除快递、日志写入失败、恢复中断、回退再中断及损坏日志。真实设备仍需验证 Android Keystore、系统文件提供器、关闭重启、低空间和跨设备迁移；JVM 合成测试不能代替这些验收。

## 任务与学习通

- 学校账号、学习通账号与 API 配置复用二级页、表单字段及底部固定操作区；学习通账号不再使用登录对话框，离开时清空密码并解除该页防截屏标记，验证中禁止返回，验证失败保留原配置。
- 账号验证成功后才使用 Android Keystore 加密保存凭据；密码不回填、不记录日志或导出。学习通接口只信任指定域名和标准端口，禁止跨域转发凭据；错误信息不暴露响应、地址、Cookie 或签名。
- 学习通支持主动刷新、课程名称与作业展示、按账号离线保存。先读取本机缓存，刷新失败保留任务；网络响应须与最新本地数据合并，不能覆盖用户编辑、删除、恢复或设置。手动任务独立保存，切换账号不影响；课程关闭时隐藏其任务，重新开启可恢复。
- `TaskChange` 让表单和 AI 共用字段校验、记录匹配和保存逻辑。修改、删除、恢复和重新打开任务时核对最新记录，包括截止时间编辑标记与删除时间。过期表单保留草稿。`ChaoxingCache.update` 和 `mergeAndSave` 在同一进程内串行完成读取、更新与保存，缓存已清空时不从旧页面重建任务列表。
- `ChaoxingCache.beginRefresh` 为每次请求建立独立标识。同一账号只允许最近一次请求提交一次，清空任务时所有旧请求失效。保存失败后重试会重新读取本机编辑。`TaskStorageTest` 覆盖乱序响应、跨账号隔离、重试和清空后重建。
- `AtomicStorage` 限制任务缓存和旧版 `.bak` 文件大小，每个文件最多 10 MiB。缓存写入前按读取规则校验字段。任务和恢复文件都在写入后分块核对内容，避免文件替换失败时误报成功。
- `TaskMatches` 为每门课程建立作业标识和原始标题索引，标识重复时不靠标题猜测。合并时，只有至少一方缺少标识且新旧两边标题均唯一，才按标题匹配。刷新计数与单条编辑沿用相同的课程匹配规则。
- `TaskList` 在任务工作线程上筛选、解析截止时间、排序和分组，最近截止卡片与每行共用同一份结果。仅翻页和跳页可以复用同一份排序结果。本机或平台快照被替换、年份变化时重新准备，倒计时在绑定行时按当前时间计算。已交给界面的缓存快照只替换、不原地编辑。主线程分帧创建控件，切换列表时读取当前滚动位置，刷新或关闭页面后忽略过期回调。
- 待交任务超过 48 项时按课程分组后的顺序分页，页面上下均可翻页，点页码可跳转。跨页课程显示本页数量，最近截止卡片保留在第一页。重建时恢复页码和滚动位置，任务减少后回到有效页。隐藏页面只保留最后一次布局恢复回调。
- 缓存沿用 schema 1 兼容旧数据，并使用 AtomicFile 保存。按课程 / 作业标识合并；失败、分页未读和无法唯一对应的数据不删除，用户明确编辑或清除的截止时间不被覆盖。
- 按课程分组展示未完成任务，删除支持撤销和恢复，不改变平台提交状态。无年份的有效截止日期按当前年份计算倒计时，不修改原始数据；未知截止时间不显示时间行，开始时间不能充当截止时间。
- 修改任务功能时检查 `TaskDeadlineTest`、`TaskPageDesignTest`、`ChaoxingDeadlineTest` 和相关缓存、刷新测试；第三方平台适配还需实际账号验证，本地测试不代表平台端到端通过。

## 开发与构建

### 界面与目录约定

- 面向用户的名称统一为 **Morrow**，官网为 `https://morrow.xvyan.cn/`，仓库为 `fangfar/Morrow`；`cn.courselens` 包名、偏好键、签名、发布资产和工具参数保留兼容名称。
- `app/` 维护原生 Java/View 界面；`web/` 为官网源码，`remote/` 为发布配置；业务检查在 `tests/`，Android 单元与仪器检查分别在 `app/src/test/`、`app/src/androidTest/`。生成目录与验收截图不提交。
- README 介绍功能、安装、隐私与反馈；官网展示实际产品及下载；开发约定集中在本文，更新记录使用 Releases。历史发布说明按对应版本保留，不将新源码能力写成已发布能力。
- 经典风格使用系统无衬线字体，主页面标题 24sp、二级页标题 18sp、正文 14–16sp、元信息 12–13sp。液态玻璃和暖纸沿用各自的标题尺寸与字体。各风格保留课表周网格、课程配色、底栏直接切换和清晰的课程分组。
- 手机竖屏、原始可用宽度为 360–599dp 时，`Appearance.wrap` 在各 Activity 独立的配置上下文中统一为 400dp 设计宽度，使不同系统显示密度下的页面比例接近；保留系统字体缩放、主题和真实像素尺寸，不修改系统或 Application 的显示指标。横屏、平板及小于 360dp 的小窗口沿用系统比例；桌面组件和通知沿用宿主比例。`PhoneScaleTest` 覆盖三个 Activity、主题重建与聊天草稿、系统资源隔离及比例一致性；显示密度变化还需隔离模拟器验收，键盘、手势与其他厂商设备需另行验证。
- Android 色板以 `values/colors.xml` 与 `values-night/colors.xml` 为准，快递色值通过资源别名复用。仅状态和操作使用强调色，课程颜色继续承担区分课程的功能。官网与 Xv Yan 主站共用暖纸色 `#FAF6EF`、深色 `#201F1C` 和陶土色强调色，应用截图和影片保留原色。
- 外观提供十种强调色（默认粉色），选择保存在独立偏好键 `accentColor`。共享 `Appearance` / `SecondaryUi` 与主题属性统一控制按钮、焦点边框、原生控件、选中面和聊天气泡；黑色在深色模式下使用浅色前景，明暗模式分别配置对比。切换重建后保留外观页和普通聊天草稿、选区。
- 独立主操作占满内容宽度。保存、删除、取消、恢复等操作共用 `SecondaryUi.actionRow`，按可用宽度和实际字号横排或纵排，保留 48dp 触控高度。具体周次按钮无阴影。任务分类下拉菜单保留草稿、焦点和选中标记。
- 「设置 → 外观 → 页面风格」默认使用经典风格。液态玻璃由 `SecondaryUi` 提供浅深色材质和共用控件，正文使用实色表面，主控件使用单色。悬浮底栏通过 `GlassBackdrop` 在 Android 13 及以上且硬件支持时采样页面，其他环境使用半透明材质。选择保存在本机 `appSettings.pageStyle`，与明暗模式和强调色独立。
- 启动图标的原图保存在 `app/artwork/launcher_art.png`，APK 只打包 `drawable-nodpi/launcher_art.webp`。更新时保持原始分辨率，使用无损 WebP。`UiConsistencyTest.adaptiveLauncherPreservesOriginalArtwork` 校验自适应图标加载和解码像素。比较 APK 大小时，使用相同构建类型与独立的全新输出目录，避免增量打包留下的空隙干扰结果。
- 「暖纸」仅对固定标题使用宋体，深色沿用暖灰色系。日期、课表摘要、课程与任务名称、AI 回复及其他动态文字使用系统字体，保留原字号和行距。动态文字即使碰巧与固定标题重名，也不要调用 `paperTitle`。
- 固定标题清单位于 `app/src/main/res/values/paper_titles.xml`。新增或修改固定标题时同步更新清单，在安装了 `fonttools==4.67.0` 的环境运行 `python app/artwork/build_paper_font.py`，再用 `python app/artwork/build_paper_font.py --check` 核对。将生成的 `res/font/paper_titles.otf` 一并提交。常规构建直接使用此文件，无需安装字体工具。完整原字体仅在 `app/artwork/` 中保留，来源为 [Noto Serif CJK SC 2.003](https://github.com/notofonts/noto-cjk/releases/tag/Serif2.003)，许可随 APK 放在 `assets/licenses/noto-serif-cjk.txt`。
- 复用 `SecondaryUi` 的尺寸常量、按钮、焦点和弹窗：间距按 4dp / 8dp 网格，普通操作至少 48dp，主要表单输入与课程选择控件至少 56dp；普通卡片使用 16dp 内边距与圆角，大面板使用 24dp 圆角。方形组件保持 1:1，横向区域由父容器宽度及内容决定尺寸；桌面组件按系统分配尺寸适配。Web 点击范围至少 44px，内容变窄时换行或纵向排列。动效沿用 `Motion`，遵循系统关闭动画及网页减少动画设置。
- 空状态提供清楚的状态和可执行操作；删除重复标题、标语与操作说明，不删除错误恢复、隐私、授权、数据覆盖提示和无障碍名称。总设置一级页依次按课表、AI 助手、外观与桌面、隐私与数据、关于分组，设置项只显示名称，不显示下方说明；模块配置继续由各模块菜单直接进入。
- UI 修改同时验证原调用方、返回来源、草稿、滚动与状态恢复。可用 `UiConsistencyTest`、`TaskPageDesignTest`、`ParcelPageDesignTest` 和 `ModuleSettingsStyleTest` 覆盖布局及本机交互；原生 Canvas 渲染不能代替设备手势、键盘、系统安装器或真实启动器验收。截图使用合成数据，输出至仓库外；官网三张截图由 `UiConsistencyTest.productScreensUseSyntheticDataAndKeepActions` 的 360dp / xhdpi 场景生成，不使用私人课表。

### 交互与动效

- 底栏、侧栏、独立快递页和 `OPEN_TAB` 共用 `PrimaryPage` 的编号、标签和图标。课表、任务、快递、AI 分别沿用 0、1、2、3。收到同一目标时，仅当主页面已显示才忽略重复跳转。若设置页仍在前台，应返回对应主页面。重建时兼容旧版 Bundle 键。

- 保留现有导航、返回来源、滚动位置、编辑草稿和无障碍焦点；删除数据分别确认，失败保留原数据。弹窗、按钮和动效复用 `SecondaryUi`、`Motion` 及现有面板组件，遵循系统动画设置。
- 三套页面风格共用 `Motion.Profile` 和可中断的进度控制。设置 → 外观 → 减少动态效果保存在本机 `appSettings.reduceMotion`，与风格、明暗、强调色独立。系统动画关闭时直接到达终态，拖动和键盘仍跟手。手动换色仅在内存短暂保留外观页画面，避免采集其他页面。手动切换外观后保留一级设置与外观页滚动位置。
- 作息编辑、任务截止和快递提醒共用 5 / 15 分钟调整按钮。作息限定同日，跨日调整仅适用于有日期的选择器。修改暂存在选择器，确定后进入表单，取消不改原值。作息按节次标明首个冲突，保存前校验课程和调课。
- 课程详情保留半屏；选择面板挂载在外层 `windowContent`，系统栏和键盘边距只处理一次。拖动、预测性返回和嵌套面板须支持取消，已改草稿退出前确认。
- 界面变更运行相关 `UiConsistencyTest`、`TaskPageDesignTest`、`PopupGeometryTest` 或 `MotionSystemTest`；JVM 检查不代替设备手势、键盘、系统安装器或真实启动器验收。

### 本地检查

安装 JDK 17、Python 3、Android SDK 34 与 build-tools 34.0.0。配置 `ANDROID_HOME`，或在被忽略的 `local.properties` 指定 `sdk.dir`。

```powershell
python tests/CheckScopeTest.py
python tests/RemoteConfigChecksTest.py
python tests/run_checks.py
python tests/ReleaseChecksTest.py
python tests/SigningChecks.py
.\gradlew.bat --no-daemon -PqaBuild :app:assembleLiteDebug :app:assembleLiteDebugAndroidTest :app:testLiteDebugUnitTest :app:lintLiteDebug
```

Linux 使用 `python3` 和 `sh gradlew`。`run_checks.py` 编译并执行 `tests/*Test.java`。`javac` 根据引用查找业务源码，脚本从编译结果识别测试包名。`:app:testLiteDebugUnitTest` 另行执行 `app/src/test/` 下的 JUnit 与 Robolectric 测试。设备专项需安装 QA 主包和测试包后运行。

Windows 上运行涉及 `AtomicFile` 覆盖已有文件的 Robolectric 测试时，可复用 `DataManagementTest.AtomicRename` 模拟 Android 文件替换行为。保留写入失败、重试与数据恢复断言。偏好保存与回退失败可用 `FailingPreferences` 注入。

本地验证使用 `-PqaBuild`，Debug 包名为 `cn.courselens.qa`，使用开发签名，Release 变体禁用。正式构建保持 `cn.courselens`，必须提供既有签名密钥并通过固定证书检查。

## 快递中心

### 单一主应用

- 后续只构建和发布一个主应用 APK，不提供快递图片识别或 OCR 插件。内部保留 `lite` 构建名以兼容脚本路径，不代表对用户提供多个版本；公开文件统一命名 `Morrow-版本号.apk`。
- 快递支持通知、粘贴文字、文字分享和手动录入；保留已有记录、撤销与恢复、提醒和桌面组件。删除图片分享入口、识图桥接与下载页面、OCR 引擎和插件 Gradle 模块；不再申请安装其他应用的权限。
- AI 聊天拍照和照片附件继续由现有多模态链路处理，不依赖 OCR。为保持已授权 URI 兼容，FileProvider 保留原 authority，仅开放私有 `ai-capture` 缓存路径。
- 既有版本和远程配置的历史字段保留兼容，不删除已发布资源；当前构建和发布流程不再生成、打包或发布插件。

### 快递测试

```powershell
python tests/run_checks.py
.\gradlew.bat --no-daemon -PqaBuild assembleDebug :app:assembleLiteDebugAndroidTest :app:testLiteDebugUnitTest :app:lintLiteDebug
adb -s SERIAL shell am instrument -w -e parcelOnly true cn.courselens.qa.test/cn.courselens.NativeChecks
```

`ParcelRulesTest` 使用合成文字覆盖取件码别名、多码、身份码和电话 / 日期排除；`ParcelAndroidTest` 验证数据库和通知识别的去重、撤销、恢复、清空与授权隔离。仪器专项 `parcelOnly` 只用 QA 合成数据；真实通知和桌面小组件仍需设备验收。

每个可用 Android 13 / 14 / 15 / 16 及以上的 QA 设备还需检查：首次拒绝/允许通知、频道关闭、通知访问授权/撤销与重新绑定、后台识别关闭后无写入；不同来源/重复通知/敏感通知过滤；文字分享、多码确认；深色及 2 倍字体；Doze / 重启 / 强行停止后的提醒延迟和提醒开关；真实启动器固定请求、尺寸、取件后刷新和隐藏码值。无设备时只能交付构建及模拟结果，不能宣称这些端到端检查通过。64 位原生库的 16 KiB ELF / APK 对齐检查也不能代替 Android 15+ 16 KiB 页设备运行。

## 多份课表与学校适配

- `TimetableStore` 绑定打开时的课表 ID。`MainActivity` 启动、切换课表和 `CourseWidget` 渲染共用 `read()`，组件点击携带读取时的 ID。首次启动按当天日期确定教学周，切换课表时恢复该课表的显示周次。
- 手动编辑课程、开学日期、作息或调课时，表单打开后保留 `TimetableSnapshot`。保存前核对当前课表和本地记录，只写入本次编辑的字段。写入失败保留草稿。清空前再次核对课表、备注和学校，保存成功后再退出学校账号。清空保留考试、学期、作息和显示周次。
- `TimetableWrite` 将同一偏好文件的相关字段一起提交。提交失败时只回退本次写入的键，原先不存在的键恢复为缺失。回退失败要提示用户核对数据。学校和网页首次导入一起保存课程与来源基线，旧版导入标记由 `Timetables.imported` 统一识别。网页重新绑定后若课程合并失败，`SchoolAccount` 尝试恢复原加密地址。两个文件之间的回退无法覆盖进程突然退出的情况。
- 仪器测试用 `NativeChecks.saveTimetableFixture` 预置合成课表。验证保存行为时通过表单提交并检查存储结果。`TimetableEditsTest` 复现跨页面编辑与课表切换，`TimetableStoreTest` 和 `TimetableSyncStoreTest` 覆盖保存故障及重试。

- 当前课表 ID 和名称列表放在 `timetables` SharedPreferences；原有课表继续使用 Activity 原偏好文件，不复制或改写已有课程格式。课表右上角菜单顶部显示当前课表名称与绑定来源，提供切换课表入口；切换列表和课表管理以副文案显示来源，并标记当前项。已适配学校显示校名，已知学校的网页来源保留校名及网页导入标记，其他网页只显示站点域名，不根据用户自定义课表名猜测学校；未导入或未绑定的本地课表明确显示未绑定来源。设置中的当前课表与切换列表支持长按名称改名，名称校验沿用 1–40 个字；只更新索引，不搬移课程数据。从设置进入新增页，取消或手动创建后返回设置；首页入口返回课表页。新增课表使用独立偏好文件，课程、学期、备注、冲突选择、调课与 `classTimes` 随课表切换。小组件读取同一当前 ID，旧课表的小组件点击不会误匹配新课表。学习通账号和作业仍使用原有独立存储。
- `ClassTimes` 以每行 `HH:mm-HH:mm` 保存作息，1–30 节，检查顺序、重叠与课程节次上界。作息页按节次显示上课 / 下课时间，使用 24 小时选择器，支持新增一节与移除末节，并沿用保存 / 放弃草稿提示。未保存该字段的旧课表沿用宿迁学院 12 节作息。新增可手动创建或选择学校导入；徐州工程学院通过个人课表接口读取已选课程及各校区日节次，支持分段周次、单双周、单周调课与无时间实践备注。不同校区作息不一致时明确拒绝合并，保留旧课表。
- 徐工院仅放行 `jwglxt.xzit.edu.cn` 的标准 HTTP/HTTPS 端口，禁止跨域或 URL 用户信息，密码使用学校 RSA/PKCS1 协议；登录成功后按课表使用 Android Keystore 加密保存账号密码，供静默刷新，不保存 Cookie。学校自动登录客户端仍限制精确域名；为兼容其他学校的网页导入，Android 网络配置允许 HTTP，其他模块继续执行各自的地址校验。该校当前 HTTP 服务不提供传输完整性和会话保密性，登录页及 README 明示限制；HTTPS 可用后应移除此例外。
- 使用 `-e timetablesOnly true` 运行多课表与徐工院合成专项，涵盖旧数据保留、新建与切换、重建恢复、14 节编辑与小组件、RSA/解析及域名边界；测试只使用临时合成课表，结束恢复索引。真实账号读取只验证第三方链路，不把私人课表或凭据放入测试资产。
- `SchoolClient.refreshCourses` 和 `WebTimetableSync` 分别负责账号与网页读取，完成后统一交给 `MainActivity.completeRefresh` 核对当前页面和课表。`TimetableSync` 负责三方合并，`TimetableSyncStore` 检查请求期间的界面与存储变化，提交合并结果。课程、作息、学期、调课、来源或保护记录变化时放弃写入。更改显示周、备注或考试不影响本次同步。若页面已经落后于本地记录，重新打开该课表后再同步。
- 学校课表同步位于课表下拉菜单的「同步课表」，课表管理页不显示刷新入口；`schoolImported` 随各课表保存，旧数据通过学校同步备注识别。每个课表绑定各自学校账号：登录成功后使用 Android Keystore 加密保存，刷新先复用当前会话，会话过期或进程重启后读取凭据静默登录；验证码、凭据失效或学校不匹配时停止后台同步并提示用户在学校账号中重新登录，不自动跳转登录页。清空当前课表时删除该课表保存的账号。同步按每份课表绑定的学校或网页来源执行，只由课表下拉菜单手动触发。导入保存未编辑的来源快照 `syncCourses`，刷新进行三方合并：来源未改动过的课程应用学校更新，用户新增、修改、删除及单次调课按课程名称整组保护；保护名称持续保存，避免学校删除后重新出现的课程被恢复。来源与本地同时出现无法可靠对应的改名时停止写入。作息被本地修改时保留，备注、学期与调整记录不覆盖。旧课表缺少来源快照时首次只建立基线，保留现有课程。课程、来源快照和保护记录同次提交，失败回滚；无效数据、空结果、同步期间课表变化或页面切换均不写入。`timetablesOnly` 同时覆盖刷新入口、后台读取、成功保存、失败保留、静默登录、验证码回退和凭据存取。

- 其他学校通过「网页导入」自行登录 HTTP / HTTPS 教务网页，读取当前页及同源框架，按系统特征调用 `WebCourseParser`：新正方网格 / 列表及 kbList JSON、旧正方 Table1、强智 kbcontent、URP 合并明细表和新 URP 周掩码 JSON，通用结构分析不依赖学校 ID：根据星期标题与节次行重建普通 / 转置周网格，展开合并单元格；明细表支持表头别名、多级表头、合并行及复合上课时间列；表格外有明确课程名标记的卡片也可解析。最后保留原有通用表格作为补充。支持明确字段、合并单元格、同格多课和非连续节次，不猜测缺失周次或节次；未标明教师或教室的文字保留为原文补充并在预览展示。同格课程无法分开、星期 / 节次与位置冲突、存在未解析的周次片段时整次导入失败，不以部分结果覆盖。网页采集脚本仅对已识别的新正方 / 新 URP 页面调用对应的只读课表接口，使用同源会话，拒绝重定向并限制大小和等待时间；返回接口数据优先于同页 DOM。宿迁学院 VPN 个人课表页复用 `SchoolClient` 的 get-data / print-data 接口及 JSON 解析，仅读取对应域名的当前网页 Cookie，在内存使用后释放，不保存网页密码；其他网页按系统解析器及通用表格规则处理，识别到不支持的系统变体时停止导入。结果必须预览并核对作息后保存；空结果、解析失败或返回时课表已改变均不覆盖数据。不支持图片、Canvas、PDF 及跨域框架。网页顶部使用紧凑操作栏与网址行，正文占满剩余空间和可用宽度；开启宽视口、整页概览与双指缩放以兼容电脑端教务页面。网页提供「上一页」与「关闭网页」操作，允许 HTTP 网页及其资源，界面提示 HTTP 连接不加密。网页不注入原生桥、不读取密码、不放行证书错误、文件或外部应用跳转；WebView 保留 Cookie 与网站存储，进入 / 退出网页导入不自动清理，离开时刷新持久 Cookie；登录是否过期由学校会话策略决定。普通课表偏好只保存站点根地址；用户确认导入时，将准确课表页 URL 使用既有 SchoolAccount 的 Android Keystore + AES-GCM 加密、按课表隔离保存（不保存网页密码），用于后台手动同步。隐藏 WebView 只读取该来源同源网页及接口，复用 Cookie 与网站存储，不弹出浏览器；证书错误、跨源登录跳转或 30 秒超时均停止，原课表保留。旧网页课表需重新进入课表页并确认导入一次以绑定地址，导入会保留已有本地改动。总设置 → 数据管理 → 清理网页数据，经确认后清除所有网页导入站点的 Cookie、网站存储、HTTP 认证和缓存，不删除课表或单独保存的学校 / 学习通账号；已适配学校继续复用各课表的加密账号，学习通继续复用其独立加密凭据。

- 通用解析按完整的周次 / 节次片段切分时间，将时刻、课程代码和未标注身份的地点 / 班级文字保留为补充；支持连续课程名节点以及同一课程的多条周次—节次配对，不把不同安排交叉合并。采集时标记计算样式隐藏的内容，通用解析排除隐藏副本和提示模板，系统专用解析器仍保留其所需元数据。`parseGeneric` 提供独立验证入口，回归不经过学校 / 系统专用解析。2026-11-07 对手机 QA 当前宿迁学院课表 DOM 的只读离线核对：73 条安排，展开 237 条课程 / 星期 / 节次 / 周次记录，与独立 DOM 校验结果一致；未验证学校接口结果、教师 / 教室自动字段归属或保存后的完整交互。私人页面和校验产物保存在仓库外。

- 网页导入预览按星期、节次排序，显示独立课程数与安排条数，复用课程详情的连续周次格式；课程名、节次 / 周次、教师 / 教室 / 教学班分行展示，原文补充可展开查看。作息编辑默认折叠，校验失败自动展开并显示错误；确认 / 继续浏览固定在弹窗底部。预览排序不改变实际导入顺序和课程字段。

- 网页导入回归：`WebTimetablePreviewTest`、`WebCourseParserTest`、`GenericWebCourseTest`、`SchoolWebSessionTest`、`WebTimetableTest`、`WebTimetableLayoutTest`、`TimetableSyncTest`、`TimetableSyncIntegrationTest`、`WebTimetableSyncTest`；采集脚本运行 `node tests/WebTimetableExtractTest.cjs`。格式参考 WakeUp 3.612 开源解析器，Apache-2.0 许可及来源保存在 `assets/licenses/wakeup-parsers.txt`。合成用例通过不等于所有学校实测通过。

## 设备验证

先核对 `adb devices -l` 的目标序列号，备份 QA 包已有偏好。只覆盖安装 QA 主包和测试包，不卸载用户正式包。

```powershell
adb -s SERIAL install -r app/build/outputs/apk/lite/debug/app-lite-debug.apk
adb -s SERIAL install -r app/build/outputs/apk/androidTest/lite/debug/app-lite-debug-androidTest.apk
adb -s SERIAL shell am instrument -w -e saveOnly true cn.courselens.qa.test/cn.courselens.NativeChecks
```

`SERIAL` 替换为已核验序列号，手机保持解锁和 App 前台。参数可换为 `longListsOnly`（240 条手动任务和 480 条临时对话，检查视图数量、双向翻页和切页后的 Java 堆采样）、`manualExamOnly`（考试详情手动删除、取消、记录与课程保留）、`chatMotionOnly`（合成聊天草稿、真实键盘升降、输入框连续高度、附件菜单与设置权限入口）、`tabStartupOnly`（冷进程下 54 份合成缓存作业的首次 / 后续底栏点击、首帧及主线程停顿）、`capsuleOnly`（冷启动恢复非零筛选、加载布局变化后的首次滑动、反向取消、点击动画及底栏无水波纹）、`chaoxingOnly`（学习通只读客户端、课程开关、删除恢复与刷新保留的合成检查）、`navigationOnly`（任务页导航、紧凑操作及普通 / 大字体布局）、`choiceOnly`（课程与调课选择器、取消和草稿保留）、`dialogLayoutOnly`（普通与大字体弹窗正文、按钮分区）、`courseSlotsOnly`、`scrollOnly`、`conflictOnly`、`adjustmentOnly`、`widgetOnly`、`widgetGuideOnly`、`widgetPinOnly`、`motionOnly`、`gestureOnly`、`performanceOnly` 或 `remoteOnly`；不指定专项参数运行全量入口。`nextClassOnly` 是历史名称，首页已无下一节提示。

`navigationOnly`、`choiceOnly`、`dialogLayoutOnly` 可追加 `-e normalFontOnly true`，只检查设备当前字号，不临时放大字体；未指定时仍覆盖普通与大字体。

`-e glassStyleOnly true` 在新建的独立 QA 模拟器上运行。测试使用合成课表、任务、快递和聊天，覆盖设置内切换、减少动态效果、四个主页面、深色与恢复经典、时间取消和跨年微调。Android 13 及以上使用硬件渲染时验证底栏对移动内容的实际折射。验收截图保存在 QA 应用内，导出至仓库外。

`longListsOnly` 在空白 QA 环境中使用内存里的合成任务和临时聊天。检查当前页控件上限及完整数据，每次翻页都核对首条任务顺序和返回最新消息后的行数。默认切换 16 次，分别在首次渲染、第 8 次和第 16 次切换后请求 GC 并记录 Java 堆占用。单独传 `-e longListSoak true` 可在同一进程中连续切换 128 次，增加第 32、64、96 次采样，最终值记录在 `afterSwitchesKiB`。比较同一设备的多个独立进程，Java 堆采样受 GC 和动画影响，不能代表进程总内存或排除泄漏。

- `pageWaitMedianMs` 和 `pageWaitP95Ms` 从发起任务页切换计到翻页渲染结束并等待主线程空闲，包含 32 ms 轮询间隔的误差。`switchesMs` 包括聊天历史往返和中间采样。录制跟踪时的结果单独分析。
- `rebuild16CpuUs` 与 `slice16CpuUs` 在同一测试线程上分别累计 16 次完整计算和复用排序后取页的 CPU 时间，单位为微秒。逐页核对两种方式的输出。这组数据只衡量列表准备成本，界面响应还受控件创建、布局、绘制和系统调度影响。

默认仪器测试用 `saveTimetableFixture` 将合成课表同步写进 QA 偏好，再修改实验课教师并核对持久化的实验内容和班级。测试嵌套页面返回时等待转场结束，选择器和表单应在同一窗口。最后一步读取学校 HTTPS 登录页，不提交账号或密码，运行时需要能访问该页面。

测试使用合成数据；正式 Activity 与 QA Activity 的偏好文件名不同，按实际包与文件核实。测试结束或中断后恢复并比较备份，不能仅凭测试的 PASS 推断用户数据未变化。小组件添加、尺寸和点击另在真实启动器验收，测试宿主不能替代它。

`widgetOnly` 和 `widgetGuideOnly` 需要 QA 测试宿主的临时绑定权限；只对 QA 包授予，在 `finally` 中撤销。它不是厂商桌面快捷方式权限，也不证明真实启动器添加成功：

```powershell
adb -s SERIAL shell appwidget grantbind --package cn.courselens.qa --user 0
try {
  adb -s SERIAL shell am instrument -w -e widgetGuideOnly true cn.courselens.qa.test/cn.courselens.NativeChecks
} finally {
  adb -s SERIAL shell appwidget revokebind --package cn.courselens.qa --user 0
}
```

真实启动器验证使用 `widgetPinOnly`，先撤销测试宿主绑定权限；它确认实际新增绑定和系统成功回调，结束后保留 QA 组件供查看。厂商拒绝请求时记录失败及手动添加指引，不把指引当作成功，不更改厂商权限绕过。

正式发布前核验：已有课表启动恢复、同步失败保留数据、课程保存与取消、多时段、调课/停课、冲突选择、切周及滚动返回、小组件、公告和更新。覆盖更新在隔离设备上保留真实格式的合成数据验证，不卸载旧版本。

### 复用隔离发布模拟器

在 Windows 上复用专用于发布验证的 AVD：

```powershell
.\tests\start_release_emulator.ps1 -AvdHome "<隔离 AVD 目录>"
```

脚本只启动或复用名为 `morrow-release-test` 的模拟器，不清空数据、不安装 APK；返回的 `emulator-5556` 是后续 adb 目标，不能替换为连接的真实手机。可以通过 `-AvdHome`、`-AvdName`、`-Port` 指定已建立的隔离 AVD；缺失 SDK 或 AVD 时先安装并创建，已有模拟器镜像及系统授权沿用，不重复下载。每次验证前确认该 AVD 只含合成数据，旧正式包、测试数据和新版签名 APK 分别核对来源与证书；按实际升级路径覆盖安装并验证课表、任务、快递与数据库迁移。脚本启动成功不是覆盖升级或真人体验验收。

## GitHub Actions

- `Android checks`：必需检查始终名为 `checks`。PR 仅修改根目录或 `docs/` 下的 Markdown 时运行文档差异检查；仅修改 `remote/config.json` 时运行配置和网站验证。main push、空差异、无法判断、其他文件或混合改动均执行完整 Android 检查。完整检查缓存 Gradle 依赖，验证无密钥签名边界、QA 主/测试 APK、单元测试和 Lint；不执行设备测试。
- `Remote configuration`：PR 只验证配置，main 上相关文件变化后部署现有 Pages；不构建或发布 APK。
- `Prepare signed release`：仅手动选择 main，拒绝已存在标签及不递增的 versionCode，构建与验证正式 APK，生成校验文件和来源元数据，创建**草稿** Release。

个人维护不要求第二位审批人，App 合入走 PR 与必需检查 `checks`，禁止强推。`release` 环境只允许 `main` 部署。以下变量仅配置在签名环境中。

```text
COURSELENS_KEYSTORE_BASE64
COURSELENS_STORE_PASSWORD
COURSELENS_KEY_ALIAS
COURSELENS_KEY_PASSWORD
```

使用既有密钥，不生成新密钥；先完成仓库外的安全备份。密钥不提供给普通检查。签名工作流需手动触发，产物先进入草稿。

## 正式发布

1. 合入已批准并完成适用设备验收的源码；提高 versionCode 和 versionName。保留包名、偏好名称、存储格式及签名指纹；修改存储时另做旧数据兼容检查。提前并行核对版本与标签、准备隔离模拟器及合成数据；本地独立检查与远端 CI 可并行，不重复运行已通过且源码未改变的检查。
2. 经发布授权后，main 必需检查通过即运行 `Prepare signed release`，选择 main 和与 versionName 对应的新标签；在授权范围内处理 release 环境审核。签名构建和独立的隔离覆盖升级准备可并行，检查结果中的来源提交必须是获准提交。
3. 核对草稿 APK、`SHA256SUMS`、`release-metadata.json`、证书及使用说明，完成隔离覆盖升级验证；经明确授权后公开草稿。现有标签和 APK 不替换。
4. 发布成功且 APK 可下载后，再通过 PR 更新 `remote/config.json` 中的版本、更新日志和 APK 地址，保留公告及人工维护的网盘地址。CI 成功或草稿 Release 不等于发布成功。
5. 核验 Pages 与 Raw 均返回 200，配置与 Git blob 一致；检查 APK 下载及旧客户端更新入口。网盘分享由维护者核对内容和有效期。

本地正式构建按 `signing.properties.example` 配置被忽略的签名属性，密钥保存在仓库外；执行 `python tests/SigningChecks.py --signed`、正式 `assembleRelease :app:lintLiteRelease`。`python tests/ReleaseChecks.py vVERSION --apk PATH`使用 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT` 检查产物，输出到 `app/build/release/`，不发布。

## 公告配置与旧版兼容

官网静态页面使用 `codex/website-*` 分支，推送分支后由现有 Android checks 完整检查；按用户要求可在检查通过后直接快进推送至 `main`，无需 PR。主分支保护和 Pages 部署条件保持不变。

网站介绍页在 `web/`，使用静态 HTML、CSS 和 JavaScript。`web/theme.js` 负责主题与站点之间的选择传递，`web/showcase.js` 负责导航和截图预览，`web/film.js` 负责横竖屏影片切换。`python tests/WebsiteChecks.py` 检查下载地址、站内锚点、图片属性及本地资源。预览时先运行 `python web/build.py`，再以 `preview/site/` 为站点根目录启动静态服务器。`Remote configuration` 在相关文件变化时检查页面与配置，main 部署时运行 `python web/build.py site`，将网站和 `remote/config.json` 打包到同一 Pages 站点，配置路径仍为 `/remote/config.json`。下载按钮的 APK 地址在构建时从配置生成并校验；`web/download.js` 使用页面内隐藏框架发起下载，避免跳离官网，并提供手动下载入口。正式 APK 发布后按发布流程更新配置并重新部署；禁用 JavaScript 时按钮仍可直接下载。`node tests/WebsiteDownloadChecks.cjs` 检查下载地址和交互。图片仅使用经过检查的合成示例，原始手机截图与设计验收截图保存在仓库外。

当前源码仅请求 `https://morrow.xvyan.cn/remote/config.json`，不再尝试 GitHub Pages 或 Raw 备用接口。连接、HTTP 或配置校验失败时保留有效缓存，并沿用检查失败提示；请求仍不跟随 HTTP 重定向。

仓库入口及配置中的 `repositoryUrl` 统一为 `https://github.com/fangfar/Morrow`，APK 下载链接使用新仓库路径，已发布资产的文件名保持实际名称。保持 `schemaVersion: 1` 和 `remote/config.json`。新版 App 的精确仓库校验与新配置必须配套部署；旧缓存中的仓库地址不再接受。已发布旧客户端的接口和仓库校验固化在 APK 内，无法由此次源码修改替换；旧版升级路径需在发布前单独核验。

公告 ID 唯一；修改同一 ID 不会重新提醒，需要新公告时用新 ID。配置最多 64 KiB / 20 条公告，链接为 HTTPS，版本以实际 versionCode 判断；检查失败保留有效缓存，不冒充“已是最新版”。线上配置校验与 App 的 `remoteOnly` 专项分别验证。

新打开 Activity 时在首帧后检查更新，从后台重新打开也会检查，绕过常规六小时缓存；Activity 重建沿用进程内请求和提醒状态。“设置 → 关于软件 → 软件更新”二级页面提供自动检查开关、手动检查及更新状态，关于页只显示更新入口，并提供官网与 GitHub 仓库入口，不显示网盘下载。自动检查开关默认开启，保存在独立 `appSettings` 偏好中，不随课表切换。关闭后不自动提示普通更新，但启动仍读取配置以判断重大更新策略。更新弹窗的“取消”只抑制本次打开；公告已读状态保持原行为。`remoteOnly` 覆盖请求、开关持久化、更新子页、强制提示与本地开关、过期策略、已安装版本、远程文案和取消去重。

应用内下载由 `UpdateDownload.java` 处理。发布时 `web/build.py site --mirror-apk` 在校验 GitHub 资产后写入 `githubApkUrl`、`apkBytes`、`apkSha256`。运行 `python tests/WebsiteUpdateChecks.py site` 验证产物。缺少这些字段时仅提供浏览器下载。自动模式在点击后并发试读各 64 KiB，优先使用先完成的线路，异常时从另一条线路重新下载一次。手动模式只使用所选线路。离开下载页会取消任务。安装前检查长度、摘要、包名、版本和签名，由系统安装器确认。QA 包与正式包身份不同，应使用同签名、同 QA 包名的更高版本合成包验证安装流程。

更新配置沿用 `remote/config.json` 的 `android` 对象及 `schemaVersion: 1`，新增字段均可省略，旧客户端会忽略它们：

```json
{
  "forcePrompt": false,
  "promptTitle": "",
  "promptMessage": ""
}
```

`forcePrompt: true` 会在存在较新版本且配置未过期时，绕过本地自动检查开关显示更新弹窗，每次打开最多一次；它不强制安装，也不锁住 App。“取消 / 立即更新”继续可用。`promptTitle`（最多 160 个 UTF-16 单元）、`promptMessage`（最多 12000 个 UTF-16 单元）分别配置弹窗标题和正文，空文本回退到版本标题和 `changelog`。布尔值和文本类型严格校验，无效配置保留有效缓存。发布重大更新时先按发布流程发布 APK，再更新版本、下载地址、文案及 `forcePrompt`；不提高版本号时，已安装该版本的客户端不会提示。当前配置默认关闭强制提示，不代表已发布新的 APK。

## 原私有仓库归档条件

归档前核验公开 `main` 的干净构建、业务回归、关键设备、签名与覆盖更新，确认必要文件、受控发布 secrets、密钥与私有 Git 历史的安全备份齐全。原私有仓库仅经单独授权后保持私有并归档，不删除。

公开历史和 v2.6 APK 曾包含真实样例课表。新源码改为合成测试数据不会清除旧记录；历史清理及旧发布资产处理需单独评估和授权，不以镜像推送、强推或重新公开私有历史解决。
