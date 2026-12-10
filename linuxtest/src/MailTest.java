import com.parekoy.bot.Mailer;
import java.io.File;

/** 0.13 test: java MailTest <file> sends it with Mailer against local test servers and the real Gmail and Telegram. */
public class MailTest {
    static void run(String what, Runnable2 r) {
        try { r.run(); System.out.println("OK   " + what); }
        catch (Exception e) { System.out.println("FAIL " + what + ": " + e.getMessage()); }
    }
    interface Runnable2 { void run() throws Exception; }

    public static void main(String[] a) throws Exception {
        File f = new File(a[0]);
        String name = f.getName();
        Mailer.Settings ok = new Mailer.Settings();
        ok.gmailSender = "bot@example.com"; ok.gmailAppPassword = "apppass"; ok.smtpHost = "localhost";
        ok.smtpPort = 587;
        run("local STARTTLS 587", () -> Mailer.sendEmailFile(ok, "reader@example.com", f, name, "epub"));
        ok.smtpPort = 4650;
        run("local SSL 4650", () -> Mailer.sendEmailFile(ok, "reader@example.com", f, name, "epub"));
        Mailer.Settings badpw = new Mailer.Settings();
        badpw.gmailSender = "bot@example.com"; badpw.gmailAppPassword = "wrong"; badpw.smtpHost = "localhost"; badpw.smtpPort = 4650;
        run("local wrong password", () -> Mailer.sendEmailFile(badpw, "reader@example.com", f, name, "epub"));
        Mailer.Settings badhost = new Mailer.Settings();
        badhost.gmailSender = "bot@example.com"; badhost.gmailAppPassword = "apppass"; badhost.smtpHost = "127.0.0.1"; badhost.smtpPort = 4650;
        run("local certificate not for 127.0.0.1", () -> Mailer.sendEmailFile(badhost, "reader@example.com", f, name, "epub"));
        Mailer.Settings nohost = new Mailer.Settings();
        nohost.gmailSender = "bot@example.com"; nohost.gmailAppPassword = "apppass";
        run("no smtp_host", () -> Mailer.sendEmailFile(nohost, "reader@example.com", f, name, "epub"));
        Mailer.Settings gmail = new Mailer.Settings();
        gmail.gmailSender = "parekoy.test.nobody@gmail.com"; gmail.gmailAppPassword = "abcdabcdabcdabcd"; gmail.smtpHost = "smtp.gmail.com";
        gmail.smtpPort = 465;
        run("real Gmail 465, made-up login", () -> Mailer.sendEmailFile(gmail, "reader@example.com", f, name, "epub"));
        gmail.smtpPort = 587;
        run("real Gmail 587, made-up login", () -> Mailer.sendEmailFile(gmail, "reader@example.com", f, name, "epub"));
        Mailer.Settings tg = new Mailer.Settings();
        tg.telegramBotToken = "123456:made-up-token";
        run("real Telegram, made-up token", () -> Mailer.sendTelegramFile(tg, "123456789", f, "\uD83D\uDCD6 Adventure Time (1) (EPUB)"));
        System.setProperty("x", "");
        Mailer.Settings tgl = new Mailer.Settings();
        tgl.telegramBotToken = a[1];
        run("local Telegram, token " + a[1], () -> Mailer.sendTelegramFile(tgl, "123456789", f, "\uD83D\uDCD6 Adventure Time (1) (EPUB)"));
    }
}
