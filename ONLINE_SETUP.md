# Pixash Play — Online Community Setup (Free Spark Plan)

Follow these steps once in the [Firebase Console](https://console.firebase.google.com/) (no paid plan, Storage, or Cloud Functions required).

## 1. Create the Firebase Project
1. Click **Create a project** and name it **`pixash-play`**.
2. Google Analytics is optional (you can disable it). Click **Create project**.

## 2. Register the Android App
1. Click the **Android** icon on the Project Overview page.
2. **Android package name**: `com.aistudio.pixash.kxmpzq`
3. **App nickname**: `Pixash Play`
4. Paste the fixed signing key fingerprints from `app/pixash-release.jks`:
   - **SHA-1**: `9E:1D:A2:98:89:06:35:67:D3:D6:21:29:1C:64:5D:BC:9B:F6:37:02`
   - **SHA-256**: `D1:2C:6F:7A:3F:98:D0:37:80:00:C6:E7:C7:14:7A:0F:D2:8A:B7:CA:DB:C8:12:FF:60:34:8F:8A:B5:6F:E4:FB`
   *(To re-verify anytime: `keytool -list -v -keystore app/pixash-release.jks -alias pixash`)*
5. Click **Register app**, then **Download `google-services.json`**.
6. Place the downloaded file at **`app/google-services.json`** (you may commit it to your private repository).

## 3. Enable Google Sign-In
1. In the left menu go to **Build → Authentication → Get started**.
2. Open the **Sign-in method** tab, select **Google**, toggle **Enable**, set the support email to **`pixash4u@gmail.com`**, and click **Save**.
3. Re-download **`app/google-services.json`** if the console prompts you so `default_web_client_id` is included!

## 4. Create Firestore Database (Production Mode)
1. Go to **Build → Firestore Database → Create database**.
2. Choose **Standard edition** and keep the database ID as `(default)`.
3. Pick a region close to your users, select **Start in production mode**, and click **Create**.

## 5. Paste Security Rules
1. Open **Firestore Database → Rules**.
2. Replace the entire editor contents with the contents of **`firestore.rules`** from the root of this repository.
3. Click **Publish**.

## 6. Seed Admin & Moderation Config Documents
In **Firestore Database → Data**, create these two documents (or sign in as `pixash4u@gmail.com` in the app's **Online → Admin** tab and tap **Initialize config**):
1. Collection **`admins`**, Document ID **`config`**:
   - Field `emails` (type: `array`): `["pixash4u@gmail.com"]`
2. Collection **`settings`**, Document ID **`moderation`**:
   - Field `requireApproval` (type: `boolean`): `true`

## 7. Composite Indexes (Optional / Auto-prompted)
Firestore may show a one-click link in Logcat the first time you query:
- `posts`: `visibility` ASC, `status` ASC, `createdAt` DESC
- `posts`: `ownerUid` ASC, `createdAt` DESC
- `posts`: `status` ASC, `createdAt` DESC
- `reports`: `handled` ASC, `createdAt` DESC
Click the link in Logcat (or create them under **Firestore → Indexes**) to enable fast paginated reads.

## 8. Rebuild the App
Rebuild debug/release APKs after placing `app/google-services.json`. Firebase initializes lazily only when you open **Online**, so app startup stays fast.
