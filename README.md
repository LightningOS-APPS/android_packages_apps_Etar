# Etar Calendar
Etar (from Arabic:  `إِيتَار`)  is an open source material designed calendar made for everyone!

> **Note:** this is the LightningOS fork of Etar with the Material 3 Expressive redesign. It isn't on Google Play or F-Droid, which carry the original [Etar](https://github.com/Etar-Group/Etar-Calendar). It ships with LightningOS, or you can build it yourself using the build instructions below.

![Etar Calendar](metadata/animation.gif)

![Etar Material 3 Expressive screens](metadata/screenshots.png)

## LightningOS: Material 3 Expressive

This fork restyles Etar with Material 3 Expressive and Monet colours, in light and dark mode.

**Views**
- **Month**: rounded day cells with event dots, plus today's agenda underneath.
- **Week**: soft rounded day lanes, centred weekday labels with today in a pill, tonal event colours, and a now-line.
- **Day**: a scalloped date badge, "N events left" / "All done for today", and tappable day pills.
- **Agenda**: month headings, a date column with today circled, and tinted rounded event cards.
- A floating pill navigation bar, a "+ Event" extended FAB, and a Today chip in the toolbar.

**Events**
- **Event details**: a tinted rounded headline card, detail and reminder cards, and reminder chips.
- **Edit event**: a ✕ / Done bar and a large title field. Filled rounded fields, tonal date and time pills, rounded dropdowns and popups, and a tidier calendar picker.
- **Repeat picker**: a rounded dialog, filled day circles, and a Done pill.

**Everything else**
- **Settings**: rounded grouped cards and Material 3 switches.
- **Widget**: a rounded Monet surface, a round add button, rounded event cards, and a live picker preview.
- A **What's new** screen that appears once after each update and stays available in General settings.
- Google Sans throughout. All new labels are translatable (`strings_expressive.xml`).


## Why?
Well, I wanted a simple, material designed and state of the art open source calendar that anyone can make better.

## Special thanks

The application is an enhanced version of AOSP Calendar. Without the help of
[Free Software for Android](https://github.com/Free-Software-for-Android/Standalone-Calendar) team, 
this app would be just a dream. So thanks to them!

## Features
- Month view.
- Week, day and agenda view.
- Uses Android calendar storage to show all synchronized calendars.
- Material Design.
- Dark and light theme.
- Support offline calendar.
- Agenda widget.
- Support sharing calendars via ICS and the ability to import/export from SD card.
- Multilingual UI.

## How to use Etar
Store your calendar on the phone only:
  - Create an offline calendar.

Sync your calendar to a server:
  - A cloud-synched calendar could be a google calendar, but you can also use
  any other public Caldav-server or even host your own (which would be the
  only way to keep full control over your data and still have ONE calendar
  usable from different devices.) To sync such a calendar to some server you
  need yet another app, e. g. DAVx5. That’s necessary because a Caldav client
  isn't included in Etar.

### Technical explanation
On Android there are "Calendar providers". These can be calendars that are
synchronized with a cloud service or local calendars. Basically any app
could provide a calendar. Those "provided" calendars can be used by Etar.
You can even configure in Etar which ones are to be shown and when adding
an event to which calendar it should be added.

### Important permissions Etar requires
- READ_CONTACTS(optional)  
  Is queried the first time an appointment is created and can be rejected. But then search and location suggestions no longer work.
->allows search and location suggestions when adding guests to an event  
- READ_CALENDAR & WRITE_CALENDAR  
->read and create calendar events

### Known issues with the ICS import feature

Etar can import ICS files, for instance, received in invitation emails.
The import feature is unstable and has a list of known bugs.
Refer to https://github.com/Etar-Group/Etar-Calendar/pull/653 as a reference to those bugs.
Use it with caution, especially, if your calendar provider automatically sends out invitation emails.

## Contribute
### Translations
Interested in helping to translate Etar? Contribute here: https://hosted.weblate.org/projects/etar-calendar/strings/

##### Google Play app description:
You can update/add your own language and all artwork files [here](metadata)

### Build instructions
Install and extract Android SDK command line tools.
```
tools/bin/sdkmanager platform-tools
export ANDROID_HOME=/path/to/android-sdk/
gradle :app:assembleDebug
```
## License

Copyright (c) 2005-2013, The Android Open Source Project

Copyright (c) 2013, Dominik Schürmann

Copyright (c) 2015-, The Etar Project

Licensed under the GPLv3: https://www.gnu.org/licenses/gpl-3.0.html
Except where otherwise noted.

Google Play and the Google Play logo are trademarks of Google Inc.

**Frosted glass** (Settings → General → Frosted glass)
- A blurred, slowly drifting backdrop in your wallpaper colours behind translucent, frosted cards and screens. Remembered
