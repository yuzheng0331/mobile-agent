# T-004 ocrAnyText 支持包装参数

目标：`ocrAnyText` 除裸字符串/数组外，再接受 `{"text": …, "region": …, "near": …, "exact": …}`，行为与 `anyText` 的同名键一致，只是判据换成 OCR。
接口：分派写在 `Builtins` 的 `ocrAnyText` 里；参数解析**复用 `ocrText` 现有的 region/near/exact 处理**，不要复制第二份。
验收：`./gradlew.bat --offline :core:test --tests '*OcrExpectationTest*'`；新增 3 条（region 内命中、region 外不命中、near 取上一动作横带）+ 既有 76 条不挂。
禁止：不改 `ocrText` 与 `anyText` 的语义；不加依赖；不碰 `docs/`、不写 `app/`。
回执：`reports/T-004.md`，只写退出码、每条用例实际观察值、改动文件。

备注：微信长按菜单那种场景要 `near`，否则整屏 OCR 每次约 3 秒。
