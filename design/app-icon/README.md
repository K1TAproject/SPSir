# 随手账本图标 · 02 一纸小票

当前图标以 [receipt.svg](receipt.svg) 为准。小票用暖白 `#FFF6E5`，底色为不透明朱红 `#B33722`。两条短线和圆点挖空，露出底色。图标四角保留实色，由启动器决定外轮廓。

- [1024 像素母图](spsir-icon-1024.png) 和五档普通图标（48、72、96、144、192 像素）都包含朱红底。
- Android 8 起使用 [自适应前景](../../app/src/main/res/drawable/launcher_foreground.xml) 和[独立背景色](../../app/src/main/res/values/launcher.xml)。前景采用 108 × 108 视口，外圈给系统裁切留出空间。
- Android 13 起另提供单色图层。如果用户开启系统主题图标，启动器会按当前系统配色着色。检查朱红底时请使用普通图标模式。

旧版绿色图标原稿 `spsir-icon-source.png` 仅作历史存档，应用不再引用。
