> Historical research log. The repository names and absolute paths below refer to
> the upstream checkouts as they existed at the time; `.old/` has since been
> removed. Current naming rules live in `doc/naming.md`.

Searched for files matching `**/LICENSE*`, 11 matches

Searched for text `SPDX-License-Identifier` (`**/thingsboard/**`), 301 results

Read

Read

Read , lines 1 to 220



Searched for regex `suffix|style|rglob|walk|SKIPPED|skip|text|binary` (`**/thingsboard-edge/tools/src/main/python/license-headers/check_license_headers.py`), 64 results

Fetched 2 resources

Read

Read
Tool execution failed: Error: ENOENT: no such file or directory, scandir '/home/haidescs/development/xpng/thingsboard/LICENSES'

Read
Tool execution failed: Error: ENOENT: no such file or directory, scandir '/home/haidescs/development/xpng/thingsboard-edge/LICENSES'

Read , lines 630 to 780

Searched thingsboard/thingsboard for "filename:LICENSE repo:thingsboard/thingsboard", 30 results



Read , lines 460 to 570

Fetched 3 resources

Read , lines 1 to 120

Read , lines 380 to 462

Read , lines 900 to 1120

Searched thingsboard/thingsboard for "path:LICENSE", no results

Searched thingsboard/thingsboard for "path:LICENSES", 1 result

## 一、结论先说

**SPDX 头不只写在 Java 里**。它写在**各类源文件/配置文件的第一行开始处**，只是不同文件用不同的注释语法：

- Java / TS / JS / SCSS / proto / Gradle → `//`
- HTML / XML / `pom.xml` → `<!-- -->`
- shell / Python → `#`
- CQL → `--`

不是“Java 代码内部”，而是**文件头**，在 `package`、`import`、根元素之前。

---

## 二、LICENSE / LICENSES 文件清单

### 1. 主仓库 `thingsboard`

| 路径 | 类型 | 说明 |
|---|---|---|
| `LICENSE` | 许可证全文 | **BUSL-1.1**（4.4+） |
| `LICENSES/Apache-2.0.txt` | 许可证全文 | **Apache-2.0**，供 SPDX 引用 |

许可证工具链（不是许可证正文，但和头检查直接相关）：

| 路径 | 用途 |
|---|---|
| `check-license-headers.sh` | 检查入口 |
| `tools/src/main/python/license-headers/check_license_headers.py` | 校验逻辑 |
| `tools/src/main/python/license-headers/README.md` | 规则说明 |
| `tools/src/main/python/license-headers/curations.json` | 人工裁定记录 |
| `tools/src/main/python/license-headers/templates/license-header.txt` | Apache-2.0 头模板 |
| `.../templates/license-header-ce-modified.txt` | Apache-2.0 AND BUSL-1.1 头模板 |
| `.../templates/license-header-busl.txt` | BUSL-1.1 头模板 |

> 按路径检索确认：主仓库除根 `LICENSE` 和 `LICENSES/Apache-2.0.txt` 外，没有其它独立 `LICENSE` 文件。

### 2. `thingsboard-edge`

| 路径 | 说明 |
|---|---|
| `LICENSE` | **BUSL-1.1** |
| `LICENSES/Apache-2.0.txt` | Apache-2.0 |
| `tools/src/main/python/license-headers/*` | 同一套头检查工具与模板 |

### 3. `tbmq`

| 路径 | 说明 |
|---|---|
| `LICENSE` | **Apache-2.0** |
| `license-header-template.txt` | 头模板（不是许可证正文） |
| `LICENSES/` | **不存在** |

### 4. PE 部署仓库

| 仓库 | 路径 | 说明 |
|---|---|---|
| `thingsboard-pe-k8s` | `LICENSE` | Apache-2.0 |
| `thingsboard-pe-docker-compose` | `LICENSE` | Apache-2.0 |

两者都**没有** `LICENSES/` 目录。

### 5. `thingsboard-pe-ui-help`

**没有 LICENSE 文件**。严格来说默认版权保留，不能当作开源内容使用。

---

## 三、SPDX 头到底在哪些文件、什么位置

### 1. 根 `pom.xml` 里的 Mycila 映射（权威规则）

`com.mycila:license-maven-plugin` 的 `mapping` 明确配置了：

| 扩展名 | 注释风格 | 实际写法 |
|---|---|---|
| `java` | `SINGLE_LINE_DOUBLESLASH_STYLE` | `// SPDX-...` |
| `ts` / `tsx` | 同上 | `//` |
| `js` / `jsx` | 同上 | `//` |
| `scss` | 同上 | `//` |
| `proto` | 同上 | `//` |
| `gradle` | 同上 | `//` |
| `conf` | `SCRIPT_STYLE` | `#` |
| `cql` | `DOUBLEDASHES_STYLE` | `--` |
| `html` / `xml` / `xhtml` / `pom.xml` | XML 风格 | `<!-- ... -->` |

### 2. 实际例子

**Java**（`common/data/.../LicenseInfo.java`）：

```java
// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package org.thingsboard.server.common.data;
```

**TypeScript**（`ui-ngx/.../license-management.component.ts`）：

```ts
// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
import { Component, OnDestroy, OnInit } from '@angular/core';
```

**SCSS**：

```scss
// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
@import "constants.scss";
```

**HTML**（https://github.com/thingsboard/thingsboard/tree/main/ui-ngx/src/app/modules/home/pages/admin/license-management.component.html）：

```html
<!--

    SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
    SPDX-License-Identifier: BUSL-1.1

-->
```

**POM / XML**：同样用 `<!-- ... -->` 放在文件最顶部。

**Shell / Python**：

```sh
#
# SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
# SPDX-License-Identifier: BUSL-1.1
#
```

### 3. 三种头模板

| 模板 | 内容 | 使用场景 |
|---|---|---|
| `license-header.txt` | `SPDX-FileCopyrightText: Copyright The ThingsBoard Authors` + `SPDX-License-Identifier: Apache-2.0` | 未修改的 CE 文件 |
| `license-header-ce-modified.txt` | 两行版权 + `Apache-2.0 AND BUSL-1.1` | CE 文件被 ThingsBoard 修改过 |
| `license-header-busl.txt` | `Copyright ThingsBoard, Inc.` + `BUSL-1.1` | 非 CE 来源的新文件 |

### 4. 哪些文件不检查

根 `pom.xml` 的 `excludes` 明确排除了：

- `**/LICENSE`
- `**/README`
- `**/*.txt`（所以头模板本身不需要头）
- `**/*.properties`
- `src/test/resources/**`
- `src/vendor/**`、`src/font/**`
- `docker/**`、`docker/haproxy/**`、`docker/tb-node/**`
- `node_modules/**`、`.gradle/**`、`.angular/**`
- 部分第三方 vendored 代码（如 `apache/cassandra/io/**`、`lwm2m-registry/**`）
- `*.log`、`*.webp`、`*.otf` 等二进制/资源文件

### 5. 执行方式

```bash
./check-license-headers.sh          # 检查
./check-license-headers.sh --fix    # 自动补/改头
```

底层流程：

```
check-license-headers.sh
  → tools/src/main/python/license-headers/check_license_headers.py
    → Maven com.mycila:license-maven-plugin:check
      → 生成 JSON 报告并比对 CE 来源
```

`curations.json` 用于人工裁定“这个文件到底算 CE、CE 修改版还是 BUSL”，每条记录带文件 SHA-256，文件一变就需要重新审核。

---

## 四、一句话总结

- **许可证正文**：根 `LICENSE` + `LICENSES/Apache-2.0.txt`。
- **SPDX 头**：分布在 Java、TS、JS、SCSS、proto、Gradle、HTML、XML/POM、shell、Python、CQL、conf 等文件的**第一行开始处**，按文件类型使用 `//`、`#`、`--`、`<!-- -->`。
- **不是只写在 Java 里**，也不是写在类/方法内部，而是**每个文件自己的头部**。

---

## 五、新平台的处理决定（2026-11-08）

1. **只保留纯文本授权信息**
   - 根 `LICENSE`：平台自身的授权正文。
   - `LICENSES`：单文件，保存第三方授权正文。
   - 源文件保留 SPDX 头；新文件使用 `Copyright SConnect`，既有文件保留原版权行。

2. **不保留任何可执行授权工具**
   - 不复制 `check-license-headers.sh`、`tools/.../license-headers/*`、Mycila 插件配置或任何联网校验脚本。
   - 不解析、不修改、不生成 SPDX 头；头信息按纯文本维护。
   - 不在构建、启动、运行时做授权校验。

3. **后端代码移除范围**
   - 删除 license claim / key / preview / clear / non-production confirmation 流程。
   - 删除 `service/license`、`dao/subscription`、license DTO、`EdgeLicenseService`。
   - 删除 `license:` 配置块与 `TB_LICENSE_*`、`NON_PRODUCTION_USE` 环境变量。
   - 删除基于授权的功能开关（scheduler、reporting、integrations、white labeling、edge add-on）。
   - 系统安装只保留“创建系统管理员 / 就绪”两种状态。

4. **保留的兼容字段**
   - 数据库中的历史 license 列与 Edge 协议中的 license 字段不参与任何逻辑；后续数据库迁移时统一删除。
   - `SwaggerConfiguration` 中的 `license` 是 OpenAPI 文档元数据（纯文本标题与链接），不属于商业授权校验。
