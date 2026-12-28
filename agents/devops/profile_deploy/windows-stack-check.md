# Windows 五角色探针复验记录

2026-12-28，独立临时目录，基线 `5a8d647b750344270234f0e0c2854351d1550707`。只改第 8 项。

## 复现与修复

在普通 Windows 会话运行原版 install 和 observe，使用临时 Git 仓库、五个新建 Profile、回环模型配置和真实 Hermes 加载器。工作目录初始只有各自的 .git。观察前后用 `git status --porcelain --untracked-files=all` 比较。旧版每个角色都多出四个文件，路径为 `%SystemDrive%/ProgramData/Microsoft/Windows/Caches/*.db`，盘符变量保持字面量。复现树原地保留，后续验证用新目录。

| 验证项 | architect | developer | devops | qa | scrum-master |
| --- | ---: | ---: | ---: | ---: | ---: |
| 旧版新增未跟踪文件 | 4 | 4 | 4 | 4 | 4 |
| 修复版新增文件或目录 | 0 | 0 | 0 | 0 | 0 |

修复使用 `GetWindowsDirectory` 返回的本机盘符。未直接继承父进程 SystemDrive 或全部环境。探针 cwd 仍为角色实际 Git 根。observe 在首次启动前及产生运行件前分别核验五树。既有未跟踪文件会阻止任何探针启动，运行中新出现的文件会阻止运行件生成，两类文件均保留。无忽略项、缓存迁移或清理逻辑。

## 实测版本

- Python 3.14.3 x64、PowerShell 7.7.1、SQLite 3.50.4。临时 Hermes 看板自动使用 DELETE 日志模式，未验证 WAL 并发。
- 干净的 Hermes 稀疏检出 `a6a705983d77be85fa50121eb5f7768f4f6c321d`。通过 `git ls-remote --tags origin 'refs/tags/v1.0.8' 'refs/tags/v1.0.8^{}'` 核对，官方标签对象 `23d9d59566e36e5ac6c611ec73328ed4af73762c` 解引用到该提交。无标签的浅检出在 get_version_info 中显示 `git.a6a7059`，source 为 git、dirty 为 False，pyproject.toml 和可编辑安装元数据均为 `1.0.6`。
- 与仓库记录的 v1.0.8 和提交前缀一致。未访问实验机，无法证明当前现场的实际提交、安装戳、工具依赖、配置或角色权限与本次环境一致。

## 复验范围

Reader `83b401d8ff9878f7250f956a7509de175cc55eca`，Gateway `3bd515ff92d72b3f5fa26f61463cccdc8c1e40e2`。按 Reader README 解包三个模块，在临时目录用比对过 SHA-256 的第 8 项修复文件进行联合验证。未修改 Reader、Gateway 工作树。身份、ACL、进程清单、GitHub 和飞书均按联合测试使用隔离替代，未访问真实看板或调用课程模型。

为排除精简环境依赖差异，最终新建完整虚拟环境，按固定版声明可编辑安装，pip 25.3、psutil 7.2.2、pywin32 311、packaging 26.4。最终结果如下。

```text
pip check                      No broken requirements found.
profile_deploy                 Ran 16 tests in 289.051s   OK (0 skipped)
stack_check.py                 Ran 1 test in 262.598s     OK
PRESERVED_TEST_CACHE           0 occurrences
```

首次组合运行在 PROFILES 5 后因精简环境缺 packaging 中止。补装 packaging 26.4 后，原样运行 stack_check.py 通过，耗时 276.771 秒。另一次在临时内存中只将用例的五次并发投递改为逐次投递，等待 health.wakes 等于当前序号并核对 WAITING 和原卡 ID 后再发送下一次，耗时 329.814 秒。原版允许合并唤醒，串行补验实际完成五次独立复扫。原版两套环境输出一致，所有成功运行均未出现 PRESERVED_TEST_CACHE，撤销启动批准及撤回 Profile 后均未再建卡。

**原版联合测试输出**

```text
PROFILES 5
startup BLOCKED_DELIVERY wakes 0 cards 0
rescan CREATED wakes 0 cards 1
wake WAITING wakes 5 cards 1
rescan BLOCKED_DELIVERY wakes 5 cards 1
wake BLOCKED_PROFILE_OR_PATH wakes 6 cards 1
```

**串行补验输出节选**

```text
wake WAITING wakes 1 cards 1
wake WAITING wakes 2 cards 1
wake WAITING wakes 3 cards 1
wake WAITING wakes 4 cards 1
wake WAITING wakes 5 cards 1
```

## 复验命令

在独立 Python 3.14 虚拟环境中使用上述固定提交的 Hermes 可编辑安装，Scripts 和实际 pwsh.exe、Git 都在 PATH。按该版 Reader README 的临时解包命令组合，其中第一项改为指定 Reader SHA，第二项改为包含本修复的第 8 项 SHA，第三项使用上述 Gateway SHA。下方 $tmp 指解包根，$src 指固定版 Hermes 检出。

```powershell
$env:SC_TEST_HERMES = $src
$env:SC_TEST_HERMES_SOURCE = $src
python -IB -m unittest discover -s (Join-Path $tmp 'agents/devops/profile_deploy') -v
if ($LASTEXITCODE) { throw 'profile regression failed' }
$log = python -IB (Join-Path $tmp 'agents/scrum-master/evidence-reader/stack_check.py') -v
$rc = $LASTEXITCODE
$log
if ($rc -or ($log -match 'PRESERVED_TEST_CACHE') -or !($log -contains 'PROFILES 5')) {
    throw 'stack failed'
}
```
