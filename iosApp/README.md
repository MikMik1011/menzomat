# iPhone card reading test

An experiment, not the iOS version of the app: one Scan button that reads the card with the shared reader and decoder over Core NFC, and shows whether it worked with a log of every command. The log and the summary leave out the name, the card number and the raw data.

It needs an iPhone 7 or later and a **paid** Apple Developer Program team, because Apple does not give the NFC entitlement to free accounts. The simulator has no NFC.

- **With a Mac:** open `iosApp.xcodeproj` in Xcode (JDK 17 installed), pick the team under Signing & Capabilities, and run it on the iPhone.
- **Without one:** the `iPhone reading test` workflow builds an unsigned `.ipa`. It has to be signed with `iosApp.entitlements` and a provisioning profile that has NFC Tag Reading before an iPhone installs it.

The app id is `st.misa.menzomat.nfctest`, so a test never claims the real one.
