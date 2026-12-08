# Project-specific ProGuard rules.

# Jakarta Mail loads the selected IMAPS provider by the class name stored in
# META-INF/javamail.default.providers.
-keepnames class org.eclipse.angus.mail.imap.IMAPSSLStore
-keepclassmembers class org.eclipse.angus.mail.imap.IMAPSSLStore {
    public <init>(jakarta.mail.Session, jakarta.mail.URLName);
}
-dontwarn javax.security.auth.callback.**
-dontwarn javax.security.sasl.**

# Jakarta Activation instantiates these handlers from META-INF/mailcap. They
# must keep both their original names and callable members after R8 shrinking.
-keep,allowoptimization class org.eclipse.angus.mail.handlers.handler_base { *; }
-keep,allowoptimization class org.eclipse.angus.mail.handlers.text_plain { *; }
-keep,allowoptimization class org.eclipse.angus.mail.handlers.text_html { *; }
-keep,allowoptimization class org.eclipse.angus.mail.handlers.text_xml { *; }
-keep,allowoptimization class org.eclipse.angus.mail.handlers.multipart_mixed { *; }
-keep,allowoptimization class org.eclipse.angus.mail.handlers.message_rfc822 { *; }
