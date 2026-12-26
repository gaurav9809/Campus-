# Loopin

**Loopin** is a privacy-focused, invite-only social circle app built around 24-hour Snaps, shared Instagram Reels, Watch-Together broadcasts, and End-to-End Encrypted (E2EE) group chat.

## Key Features

### 1. Private Invite-Only Circles & Google Sign-In
- Invite-code based private circles with **Google Sign-In**.
- Join-request approval flow managed by the Circle Admin; once approved, the device unlocks the **E2EE group key**.
- **Screenshot & screen-recording protection** via `FLAG_SECURE` (can be temporarily toggled off during preview/testing).

### 2. Snaps (24-Hour Ephemeral Camera Stories)
- Built-in **CameraX** capture: single tap for photo Snaps, press-and-hold for video Snaps.
- Includes gallery picker, flash control, front/back camera switching, and preview.
- Snaps automatically expire after **24 hours**, with seen/view counts and sender avatar + display name.

### 3. Reels (Circle Reels + My Instagram)
- **Circle Reels:** Auto-plays via Instagram web with native Like, Comment, and Share actions, plus Loopin's own Like, Comment, and Unsend (Delete) controls.
- **Direct Share from Instagram:** Share links (`Share → Loopin`, supporting `/reel/`, `/share/reel/`, `/reels/`, and `instagr.am`) straight into Circle Reels and optionally into encrypted chat.
- **My Instagram:** Device-local Instagram Reels browser opening on `/reels/` for one-tap sharing (no passwords stored or uploaded).
- **Watch-Together Live Broadcast:** Admins can broadcast a Reel live and keep permitted circle members in sync.

### 4. End-to-End Encrypted (E2EE) Group Chat
- **AES-256-GCM** encrypted messaging supporting text, photos, GIFs, stickers, voice notes (with waveform playback), and clickable Reel links.
- Displays sender avatar and name on messages; deleting a message shows `"This message was deleted"` to members.

### 5. Notifications & Custom Sound
- Alerts for new Snaps, Reels, and chat messages with sender name and avatar.
- Supports custom notification sounds or silent mode.

### 6. Themes, Profile, Admin Panel & In-App Updates
- **7 Themes:** Aurora Glow, Insta Dark, Insta Light, Winter Ice (with live snowfall effect), Sunset Glow, Neon Mint, and Ocean Blue.
- **Creator Admin Panel:** Pause/resume Circle Reels, manage per-member Reels permissions, control live Watch-Together broadcasts, approve members, rotate/toggle invite codes, and create new circles.
- **In-App Updates:** Version check in Profile and update prompts on launch (admins can publish via GitHub `owner/repo` or release APK URL).

## Screenshots

| Snaps | Reels | Chat | Profile |
| :---: | :---: | :---: | :---: |
| ![Snaps](screenshots/snaps.png<img width="890" height="1953" alt="IMG_20261226_115502" src="https://github.com/user-attachments/assets/a8952917-c8b3-4488-b263-ad29c32d10ce" />
<img width="908" height="1949" alt="IMG_20261226_115528" src="https://github.com/user-attachments/assets/16b7f30f-1788-45b9-93bb-68b1b41a4bdb" />
<img width="886" height="1927" alt="IMG_20261226_115546" src="https://github.com/user-attachments/assets/c884f7c6-bab3-4178-87a6-3f4751977386" />
<img width="874" height="1934" alt="IMG_20261226_115602" src="https://github.com/user-attachments/assets/05dcb9bf-9bd5-4cb1-9695-43112f41be71" />
) | ![Reels](screenshots/reels.png) | ![Chat](screenshots/chat.png) | ![Profile](screenshots/profile.png) |

## Security & Privacy Notes
- Keep `FLAG_SECURE` enabled in production builds.
- Rotate invite codes periodically and avoid publishing real invite codes or personal account identifiers in public repositories.
- Optional metadata integrations (such as `INSTAGRAM_ACCESS_TOKEN` if used by your deployment) should be stored in secrets/environment variables, never in source control.

## Getting Started
1. Clone the repository.
2. Configure authentication, backend/secrets, and release update metadata as required by your build setup.
3. Build and run on an Android device or emulator.

## License
Add your preferred license (for example, MIT) in a `LICENSE` file.
