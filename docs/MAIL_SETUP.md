# 邮箱设置说明

本应用通过 IMAPS（SSL/TLS，端口 `993`）只读连接你的邮箱，**切勿在应用内输入邮箱登录密码**。QQ、网易 163 / 126 和 Gmail 均需使用服务商提供的客户端授权码或应用专用密码；Outlook.com 使用微软官方浏览器 OAuth 登录。

## QQ 邮箱

1. 在电脑或手机浏览器登录 QQ 邮箱网页端，进入 **设置 → 账号 / 邮箱安全**。
2. 找到 **POP3 / IMAP / SMTP / Exchange / CardDAV / CalDAV 服务**，开启 **IMAP/SMTP 服务**。
3. 按页面验证提示生成 16 位 **客户端授权码** 并保存。
4. 在同页检查 **收取选项**，建议将“收取最近 30 天的邮件”调整为 **全部邮件**（否则只能扫到近 30 天的 12306 订单）。
5. 打开本应用，点击 **添加邮箱** → 选择 **QQ 邮箱**，填入完整邮箱地址与刚刚生成的授权码，点击 **测试并保存**。

- 服务器：`imap.qq.com:993`（SSL/TLS）。

## 网易 163 邮箱

1. 登录 163 邮箱网页端，进入 **设置 → POP3/SMTP/IMAP**。
2. 开启 **IMAP/SMTP 服务**。
3. 在客户端授权密码管理中新增并生成 **授权码**。
4. 如有“收取邮件范围”或安全策略设置，确认允许第三方客户端收取全部历史邮件。
5. 打开本应用，点击 **添加邮箱** → 选择 **网易 163 邮箱**，填入完整邮箱地址与授权码，点击 **测试并保存**。

- 服务器：`imap.163.com:993`（SSL/TLS），应用会在登录后自动发送网易要求的 IMAP `ID` 客户端标识。

## 网易 126 邮箱

1. 登录 126 邮箱网页端，进入 **设置 → POP3/SMTP/IMAP**。
2. 开启 **IMAP/SMTP 服务** 并生成 **客户端授权密码**。
3. 确认邮箱安全设置允许第三方客户端收取全部历史邮件。
4. 打开本应用，点击 **添加邮箱** → 选择 **网易 126 邮箱**，填入完整邮箱地址与授权码，点击 **测试并保存**。

- 服务器：`imap.126.com:993`（SSL/TLS），应用会在登录后自动发送网易要求的 IMAP `ID` 客户端标识。

## Gmail（个人账号）

1. 登录 Google 账号管理页，确保已开启 **两步验证（2-Step Verification）**。
2. 进入 **安全性 → 应用专用密码（App passwords）**，新建一个应用名称并生成 16 位应用专用密码。
3. 打开 Gmail 网页端 **设置 → 转发和 POP/IMAP**，确认已启用 IMAP 访问。
4. 打开本应用，点击 **添加邮箱** → 选择 **Gmail**，填入完整邮箱地址与该 16 位应用专用密码（去掉空格或直接粘贴均可），点击 **测试并保存**。

- 服务器：`imap.gmail.com:993`（SSL/TLS）。
- 注意：部分受机构托管的企业 / 教育 Gmail 账号可能不提供应用专用密码或强制要求 Google OAuth，此类账号暂不支持；设备网络需能正常连接 Google 邮件服务器。

## Outlook.com（个人 Microsoft 账号）

### 普通用户使用

1. 登录 Outlook.com 网页版，进入右上角 **设置（齿轮）→ 邮件 → 同步电子邮件**，启用 **允许设备和应用使用 IMAP** 并保存。
2. 在本应用首页点击 **登录 Outlook**。
3. 填入完整 Outlook 邮箱地址（如 `name@outlook.com`），点击 **在浏览器中登录 Microsoft**。
4. 在系统浏览器中使用同一邮箱账号登录并完成授权；回到应用后会自动测试 IMAP 连接，并使用 Android Keystore 加密保存刷新令牌。

- 服务器：`outlook.office365.com:993`（SSL/TLS + XOAUTH2）。
- 授权失效时，在账号卡片点击 **重新授权** 即可；企业或学校 Microsoft 365 账户可能受组织管理员限制 IMAP 或第三方应用授权。

### Microsoft Entra 应用注册（自行拉取源码编译必填）

公开仓库默认不包含作者的 Outlook OAuth 客户端配置；他人拉取源码直接编译时，应用内的 Outlook 登录入口会显示未配置提示并禁用，需自行注册 Entra 应用后启用：

1. 在 [Microsoft Entra 管理中心](https://entra.microsoft.com/) 创建应用注册，受支持的账户类型选择包含 **个人 Microsoft 账户**。
2. 在 **身份验证 → 添加平台** 中选择 **Android**：
   - 包名填你的 `applicationId`（默认为 `com.railtrace.mailimporter`）。
   - 签名哈希填你自己签名证书（Debug 或 Release）的 **SHA-1 Base64**。
3. 确认平台下生成的重定向 URI 形如 `msauth://<applicationId>/<urlEncodedSha1Base64>`。
4. 在“高级设置”中将 **允许公共客户端流** 设为 **否** 并保存（本应用采用 Android 系统回调 + 授权码 + PKCE 流程）。
5. 复制仓库根目录的 `outlook.properties.example` 为 `outlook.properties`（已加入 `.gitignore`），填写如下配置后重新编译安装：

```properties
outlookClientId=<你的应用(客户端) ID>
outlookRedirectPath=/<你的签名证书 SHA-1 Base64>
```

参考：[Microsoft Entra 添加 Android 重定向 URI 说明](https://learn.microsoft.com/en-us/entra/identity-platform/how-to-add-redirect-uri)。

## 常见问题

- **提示“登录失败 / 认证失败”**：请确认填写的是邮箱网页端生成的**客户端授权码 / 应用专用密码**，而不是日常登录邮箱的网页密码；Gmail 请确认使用的是 16 位应用专用密码。
- **提示“连接超时”**：请切换 Wi-Fi / 移动网络重试，并确认手机系统日期与时间准确；使用 Gmail 或 Outlook 时需确保当前网络可连通对应服务器。
- **只能扫到最近几天的行程**：请回到邮箱网页端检查 IMAP“收取范围”设置，QQ 邮箱与网易邮箱默认可能只允许收取最近 30 天邮件，需改为 **全部邮件** 后开启 **强制全量重扫**。
- **邮箱里有 12306 邮件但扫描结果为空**：应用仅识别发件人为 `12306@rails.com.cn` 的订单邮件；若邮件被自动归档或分类到其他文件夹，请点开账号卡片的 **选择邮件夹** 勾选对应目录，并检查 **扫描起始日期** 是否设置过晚。
- **自编译安装包无法点击“在浏览器中登录 Microsoft”**：源码默认未附带 `outlook.properties`，请按上方「Microsoft Entra 应用注册」章节完成配置后再编译，或直接使用官方发布的 Release APK。
