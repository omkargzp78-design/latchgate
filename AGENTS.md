# Maintaining LatchGate

Each user-requested app update gets a separate release after verification. Documentation, CI and gallery changes do not change the APK version. Preserve existing tags, release assets and Android signing identity.

1. Check the latest GitHub release, Git status and available memory. Use one below-normal priority Gradle worker and avoid a local emulator on the 4 GB laptop.
2. Run tools/Next-Version.ps1 to preview a version, then use -Apply once for that app release. Increment the beta suffix during testing. Use stable for graduation, patch for fixes, minor for features and major for breaking changes. Always increment versionCode.
3. Update CHANGELOG.md, RELEASE.md and the README download links. Build the release and run the manifest and storage checks in AGENT_HANDOFF.md. Sign locally with tools/Sign-Local.ps1. Verify the package ID, version, alignment and certificate. The SHA-256 certificate fingerprint must be c31fdda30a6d1af07d16c7ae25327a95ad66ccaee4815100dc2cda9fb756b6b7.
4. Push the reviewed source commit to main. Use gh release create with the new version tag, --target set to the exact built commit SHA, the signed APK and checksum, and --notes-file RELEASE.md. Use --prerelease for betas. Verify both published assets against the local files. Fetch the new tag. Never push signing material.
5. Run the Android screenshots workflow against the published version. Review all captures for errors and sensitive data before updating the gallery. Disclose testing limits and any failures in the handoff.
