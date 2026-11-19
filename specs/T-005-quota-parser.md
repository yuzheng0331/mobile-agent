# T-005 任务名数量解析

## 目标

任务表没有结构化数量字段，数量写在名字里（`赞藏各300,评论100`、`100点赞50关注50评论`、`关赞藏评各100`）。解析出每种动作的目标数，供任务包决定“每个号做几次”。

## 接口（逐字）

```kotlin
package dev.phoneagent.core.quota

data class Quota(
    val like: Int = 0,
    val favorite: Int = 0,
    val follow: Int = 0,
    val comment: Int = 0,
    val forward: Int = 0,
    /** `共N` 这种合计数：拆不开就不猜，原样放这里 */
    val shared: Int? = null,
    /** 没看懂的片段，供人工核对 */
    val unknown: List<String> = emptyList(),
)

fun parseQuota(name: String): Quota
```

## 解析规则

- 别名：`赞`/`点赞`→like；`藏`/`收藏`→favorite；`关`/`关注`→follow；`评`/`评论`→comment；`转`/`转发`→forward。
- `各N`：作用于同一分句里前面列举的动作（`赞藏各300` → 两个都是 300）。
- `N动作`：N 就是该动作的数量（`100点赞`）。
- `共N`：前面列举动作的**合计**，拆不开 → `shared = N`，不猜分配。
- 全角数字先转半角；括号里的客户代号（如 `(铭)`）、地名、标点一律忽略。
- 解析不出的数字片段进 `unknown`。

## 验收

`./gradlew.bat --offline :core:test --tests '*QuotaTest*'`

| 输入 | 期望 |
|---|---|
| `赞藏各300,评论100` | like=300 favorite=300 comment=100 |
| `100点赞50关注50评论` | like=100 follow=50 comment=50 |
| `关赞藏评各100` | follow=100 like=100 favorite=100 comment=100 |
| `关注150,赞藏共50` | follow≠0，shared=50，不把 50 摊到 like/favorite |
| `(铭)50关注` | follow=50 |

再加一条：全角数字 `５０关注` → follow=50。

## 禁止

- 不加依赖；不读文件、不联网。
- 测试只用合成名字，**不放真实店铺名**。
- 不碰 `docs/`、`app/`。

## 回执

`reports/T-005.md`：退出码、每条用例实际观察值、改动文件。
