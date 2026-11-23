# rat-c2

Android 设备管理 C2（Command & Control）系统 —— 服务端 + Web 面板 + 客户端源码。

自用研究项目，用于理解移动端远程管理架构：WebSocket 长连接、指令下发、数据回传、Web 面板实时同步。

---

## 组成

```
rat-c2/          服务端 + Web 面板（Node.js，750 行）
├── index.js     300 行  HTTP + WebSocket 服务，面板鉴权、设备路由、数据落库
├── panel.html   403 行  管理面板（设备列表 / 指令下发 / 数据查看 / 实时日志）
├── login.html    54 行  登录页
├── deploy.sh            Ubuntu 22.04 一键部署（Node 20 + PM2 + UFW）
└── package.json         唯一依赖 ws@^8.18

rat-client/      Android 客户端（Kotlin，21 个 .kt）
├── app/src/main/java/com/rat/client/
│   ├── Config.kt            服务端地址 / 设备 ID
│   ├── Connection.kt        WebSocket 连接与断线重连
│   ├── BootReceiver.kt      开机自启
│   ├── net/Dispatcher.kt    指令分发
│   ├── admin/AdminReceiver   设备管理权限（无障碍、设备管理员）
│   ├── admin/AccService.kt   无障碍服务
│   └── module/              13 个采集模块
│       ├── Module.kt          模块接口
│       ├── InfoModule.kt      设备信息
│       ├── ContactsModule.kt  通讯录
│       ├── SmsModule.kt       短信
│       ├── CallLogModule.kt   通话记录
│       ├── CallModule.kt      拨号
│       ├── PhotosModule.kt    相册
│       ├── FileModule.kt      文件列举
│       ├── CameraModule.kt    相机
│       ├── MicModule.kt       录音
│       ├── LocModule.kt       定位
│       ├── PermModule.kt      权限申请
│       └── LockModule.kt      锁屏
```

---

## 架构

```
┌──────────────┐   WebSocket    ┌──────────────┐   WebSocket   ┌──────────────┐
│  Web 面板     │ ─────────────▶ │  C2 服务端    │ ◀──────────── │ Android 客户端│
│  (浏览器)     │ ◀───────────── │  (Node.js)   │ ─────────────▶ │  (Kotlin App) │
└──────────────┘   token 鉴权    └──────────────┘   hello / 指令  └──────────────┘
                                        │
                                        ▼
                                  data/<deviceId>.json
```

**同一条 WebSocket 路径，按首包区分角色：**

| 首包 | 角色 | 行为 |
|---|---|---|
| 无（走 `/panel?token=xxx`） | 面板 | 鉴权通过后加入 `panels` 集合，接收设备列表与结果广播 |
| `{hello: deviceId, info: {...}}` | 设备 | 注册进 `devices` Map，等待指令 |

**指令流：**

```
面板 ──{type:'cmd', deviceId, id, cmd, args}──▶ 服务端
                                              │ 查 devices.get(deviceId).ws
                                              ▼
                                    设备 ──{id, cmd, args}──▶ 执行
                                          ──{id, result}──▶ 服务端
                                                            │ storeResult() 落库
                                                            ▼
                                              广播给所有面板
```

**数据落库：** `data/<deviceId>.json`，按类型分组（`contacts` / `sms` / `calllog` / `photos` / `loc` / `info`），每次结果回传后合并写入，服务端重启时从文件恢复设备列表（离线设备也保留）。

---

## HTTP 路由

| 方法 | 路径 | 说明 |
|---|---|---|
| `POST` | `/api/login` | 登录，返回 token（默认 `admin` / `123456`，环境变量可改） |
| `GET` | `/panel` | 面板页，需 `?token=` |
| `GET` | `/apk` | 下发客户端安装包 |
| `GET` | `/api/devices` | 设备列表（JSON） |
| `WS` | `/` | 面板与设备共用入口 |

---

## 部署

```bash
bash deploy.sh
```

脚本会：装 Node 20 → 复制代码到 `/opt/rat-c2` → `npm install --production` → PM2 起进程（`c2`，300M 内存上限）→ UFW 放行端口。

阿里云 ECS 还必须在控制台安全组放行 TCP 8080。

改默认账号：

```bash
PANEL_USER=you PANEL_PASS='strong-password' PORT=8080 pm2 restart c2 --update-env
```

---

## 客户端构建

`rat-client/` 是标准 Gradle 工程：

```bash
cd rat-client
./gradlew assembleDebug
# 产物 app/build/outputs/apk/debug/app-debug.apk
```

`Config.kt` 里填服务端地址（`ws://<公网IP>:8080`）和设备 ID。

---

## 配置

| 环境变量 | 默认值 | 说明 |
|---|---|---|
| `PORT` | `8080` | 监听端口 |
| `PANEL_USER` | `admin` | 面板账号 |
| `PANEL_PASS` | `123456` | 面板密码 |

**上线前务必改掉默认密码。** 代码里的默认值只是为了本地起得来。

---

## 数据目录

```
data/          设备数据，<deviceId>.json
loot/          采集产物落盘
apk/           下发的客户端安装包
```

`data/` 和 `loot/` 不进版本库，见 `.gitignore`。

---

## 备注

- 单进程内存上限 300M，PM2 超限自动重启
- 设备断线不清除，`ws` 置 `null`，面板显示离线但历史数据可查
- 面板 token 存内存，服务端重启需重新登录
- 无数据库，纯 JSON 文件，适合小规模自用
