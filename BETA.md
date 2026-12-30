# JB Stream Pro 1.3.0 beta 1

For Android TV testing only. The app label is **JB Stream Pro Beta** and its ID is `com.jb.streampro.beta`. Keep the annual app installed. This debug build has its own preferences and signing key. It does not include the annual service configuration. Use a provider-authorized test account. Do not post credentials or screenshots containing identifiers in issues.

## Test checklist

- On first launch, enter your provider's portal and assigned MAC in portal settings. Confirm that the annual app remains unaffected.
- In a channel list, press OK to preview. Press OK on the same channel again for full screen. Try a second channel and verify that only one audio stream plays.
- Use Up and Down in the list, then in full screen. Confirm Back restores the list and clears old playback text.
- Check Movies, Shows and Favourites labels on a 1080p TV. Check a movie's poster and grid position after Back.
- Open a non-first episode in Shows and Serials. Play it, go back and check focus. Check that loading feedback appears during buffering.
- Test reconnect, delayed loading, missing artwork and a cold launch. Report device, Android version and steps without portal data.

This is a test build. Do not use it as a production update. Rebuilding on a different runner can change the debug signing key.
