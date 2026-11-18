# Panel2: a GNOME 2 style home screen for Android

- **Top panel:** Applications (sorted into categories), Places and System menus, app launchers you pin, battery, and a clock that opens a calendar when you tap it.
- **Bottom panel:** a Show Desktop button, a scrollable window list of the apps you've opened, and an All Applications button.
- **Desktop:** Home Folder and Computer icons, plus any apps you add.
- **Themes:** light, dark or follow the phone's setting, six highlight colours, and adjustable panel opacity.
- **Wallpapers:** six built-in gradients, your own photo, or the phone's wallpaper. You can also set the Panel2 wallpaper as your phone and lock screen wallpaper.

## Build it on GitHub (works from a phone)

1. On github.com, create a new repository (for example, `Panel2`).
2. Choose **Add file › Upload files** and upload `Panel2.zip` as it is. Don't unzip it.
3. Choose **Add file › Create new file**, name it `.github/workflows/build.yml`, paste in the contents of `.github/workflows/build.yml` from this project, and commit it.
4. Open the **Actions** tab. The build takes about 5 minutes. When it finishes, open the run and download **Panel2-apk**.
5. Unzip the download in My Files and tap `app-debug.apk` to install it.
   - Samsung: if the install is blocked, turn off **Settings › Security and privacy › Auto Blocker**, and allow My Files to install unknown apps.

To update the app later, upload a new `Panel2.zip` over the old one. GitHub rebuilds it automatically, and the new APK installs over the old one.

## Set up on the phone

1. Open Panel2 and tap **Finish setting up Panel2**.
2. **Default home app:** pick Panel2.
3. **Taskbar tracking:** go to Settings › Accessibility › Installed apps › Panel2 and turn it on.
   - If the switch is greyed out: open App info › ⋮ › **Allow restricted settings**, then try again.
4. In App info › Battery, choose **Unrestricted** so One UI doesn't stop the panels.

## How it works

- `MainActivity` is the home screen.
- `PanelService` is an accessibility service. It sees which app comes to the front (package names only) and draws the panels as overlay windows. Each overlay window grows to full screen only while a menu is open.
- Android doesn't tell other apps when an app is closed. So the window list shows apps you've opened since tracking started. Long-press a button to remove it from the list.
- Long-press a window list button to pin the app, hide the panels in that app (useful for games and video), or open App info.
