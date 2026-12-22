# Connecting Google Drive

Google only lets an app into Drive through a Google Cloud project. Larder doesn't come with one: you make your own, so your use is never on anyone else's account, and theirs is never on yours. It takes about ten minutes, once. A computer is easier, but a phone works. Google moves these pages around, so a label may differ slightly.

1. Open [console.cloud.google.com](https://console.cloud.google.com/), sign in, and create a project called **Larder**. **Don't add a billing account.** You don't need one.
2. Go to **APIs & Services > Library**, find **Google Drive API** and press **Enable**.
3. Open **Google Auth Platform** and press **Get started**. App name **Larder**, your email for both addresses, audience **External**.
4. Under **Data access**, press **Add or remove scopes**, tick `https://www.googleapis.com/auth/drive`, and save.
5. Under **Branding**, set the home page to `https://github.com/manor7777/Larder` and the privacy policy to `https://github.com/manor7777/Larder/blob/main/docs/privacy.md`, add `github.com` as an authorised domain, and save. Leave the logo empty: adding one means Google has to verify the app. Then, under **Audience**, press **Publish app**. You don't need to submit it for verification for your own use. (Left in testing, you would have to add yourself as a test user, and Google would sign you out every seven days.)
6. Under **Clients**, press **Create client** and choose **Desktop app**. Not Android: that kind has no keys to paste. Download the JSON file it offers straight away, because Google may not show the secret again.
7. In Larder, tap **Google Drive**. Open the JSON file, copy everything in it, and paste it into the first box. Both boxes fill themselves in. You can also paste the client ID and secret one at a time. Press **Save keys**.
8. Press **Sign in with Google**. Your browser opens and Google warns that it hasn't verified the app, because you made it yourself: choose **Advanced**, then **Go to Larder**. Tick the box for Drive if there is one, and finish.

Keep the JSON file private, or delete it once Larder is connected.

## More than one account
**Settings > Add another account**, then choose the account when Google asks. It uses the keys you've already saved, so there's nothing new to set up. Each account gets its own card on Home and its own button in Search, and you can copy files between them.

For a work or school account, the organisation's administrator may have to allow your project first. If Google says the app is blocked, that's why. An administrator can allow it by its client ID in the Google Admin console, under **Security > Access and data control > API controls**.

## Shared files and shared drives
Open an account and use the buttons along the top: **My Drive**, **Shared with me**, and **Shared drives** if the account belongs to any. Search covers all of them. What you can change depends on the access you've been given.

## What it costs
Nothing for normal use. Google's limits are far above what one person reaches. It has said it plans to [charge for going over them](https://developers.google.com/workspace/drive/api/guides/quotas), which is why Larder uses your own project and why step 1 says to leave billing off.

## If something goes wrong
- **"Google doesn't recognise that client ID and secret":** they don't match, or the client was deleted. Remove the keys in Larder and paste them again.
- **"The Drive API isn't switched on":** step 2 was missed, or was only just done. Wait a few minutes.
- **The browser can't open the last page:** go back to Larder and check it still says *Waiting for Google*. It waits five minutes. Try again if not.

## Removing access
**Settings > Disconnect** signs that account out and keeps your keys. **Remove these keys** on the sign-in page forgets those and every account. You can also remove Larder from [your Google account's connections](https://myaccount.google.com/connections), or delete the project.
