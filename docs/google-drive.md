# Connecting Google Drive

Google only lets an app into Drive if it belongs to a Google Cloud project. This is a one-off, free, and takes about ten minutes. Google moves these pages around, so a label may differ slightly.

1. Open [console.cloud.google.com](https://console.cloud.google.com/), sign in, and create a project called **Larder**.
2. Go to **APIs & Services > Library**, find **Google Drive API** and press **Enable**.
3. Open **Google Auth Platform** and press **Get started**. App name **Larder**, your email for both addresses, audience **External**.
4. Under **Clients**, press **Create client** and choose **Android**:
   - Package name: `app.larder`
   - SHA-1: `E3:AE:AE:C2:67:A7:86:4F:08:EB:B0:D6:40:F6:F8:73:0B:2F:D5:47`
5. Under **Data access**, press **Add or remove scopes**, tick `https://www.googleapis.com/auth/drive`, and save.
6. Under **Audience**, press **Publish app**. If you leave it in testing, add yourself as a test user, but Google then signs you out every seven days. You don't need to submit it for verification for your own use.
7. In Larder, tap **Google Drive**. Google warns that it hasn't verified the app, because you made it yourself: choose **Advanced**, then **Go to Larder**.

There is nothing to paste into Larder. Google recognises it by its package name and signing key, so a build signed with any other key needs its own client in step 4.

**"Google doesn't know this app yet"** means step 4 is missing, has a typo, or was only just saved. Google can take a few minutes to notice.

To remove access, use **Settings > Disconnect** in Larder, or [your Google account's connections](https://myaccount.google.com/connections).
