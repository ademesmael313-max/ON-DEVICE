# Play Console — Photo and Video Permissions declaration

Paste into Play Console → Policy → Photo and video permissions when
asked why SnapSort needs broad photo access instead of the system
photo picker. (SnapSort declares `READ_MEDIA_IMAGES`,
`READ_EXTERNAL_STORAGE` up to API 32, and
`READ_MEDIA_VISUAL_USER_SELECTED` for Android 14+ partial access.)

---

SnapSort is a screenshot organizer. Its core functionality is to
automatically discover, read (OCR), classify, and index **all** of
the user's screenshots so they can be searched and filed into
folders. This must happen continuously and without per-photo user
selection: new screenshots appear throughout the day (including
while SnapSort is in the background, via a MediaStore content
trigger), and the value of the app is that everything is already
indexed when the user opens it.

The Android photo picker cannot support this core functionality:
it returns only photos the user manually picks at that moment,
which would prevent automatic indexing, background discovery of
new screenshots, and cleanup of the local index when originals are
deleted. Broad photo access is therefore necessary for the app's
primary purpose, not merely convenient.

Access is scoped and privacy-preserving:

- SnapSort reads only images, and only in screenshot folders
  (manufacturer screenshot directories plus folders the user
  explicitly adds in Settings). It requests no video access.
- All processing (OCR, classification, indexing) happens entirely
  on the device. Photos and recognized text are never uploaded,
  shared, or used for advertising or analytics.
- On Android 14+, users may grant access to selected photos only;
  SnapSort then indexes just those and never deletes index entries
  for photos it cannot see.
- The permission is requested in context during onboarding, after
  a plain-language privacy explanation, and can be revoked at any
  time in system Settings, after which SnapSort stops seeing new
  photos. Original files are never modified or deleted by SnapSort.

If broad access is denied, SnapSort still works as a manual
gallery browser over whatever access the user granted.
