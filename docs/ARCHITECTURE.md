# 架构与数据边界

## 数据流

`IMAPS 只读连接 → 候选邮件筛选 → MIME 文本提取 → 行程解析 → 订单状态归并 → 本地审核 → XML`

## 本地持久化

- `mail_accounts`：提供商、备注、加密邮箱地址、可选加密授权码。
- `scan_cursors`：每个账号和邮件夹的 UIDVALIDITY、最后 UID。
- `message_index`：邮件标识哈希、解析状态和加密解析结果。
- 不保存主题、发件人、邮件正文或附件。

## XML 兼容

- `railTraceBackup version="1"`
- UTF-8
- 每个文件不超过 1000 条和 5 MB
- 不写小程序内部 `_id`、指纹、时间戳、城市和坐标
- `sourceType=order`
- `parseVersion=4`

## 只读保证

- 文件夹使用 `Folder.READ_ONLY` 打开。
- 设置 `mail.imaps.peek=true`。
- 不执行 STORE、MOVE、COPY、APPEND、EXPUNGE 或 DELETE。

