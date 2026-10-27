# "Your Shelf" Calm Seller Dashboard Implementation Plan

Redesign the Profile tab (`ProfileActivity` and `activity_profile.xml`) into "Your shelf" — a calm seller dashboard meeting all specified design guidelines.

## Proposed Changes

### Colors & Styling
#### [NEW] [colors.xml / values](file:///C:/Users/themb/OneDrive/Documents/SowetoConnect/app/src/main/res/values/colors.xml)
- Define accent `#2F5BD3`, background `#F5F6F8`, primary text `#1B2230`, secondary text `#566074`, urgent text `#9A4A06`, border `#DDE1E8`, divider `#ECEFF3`, thumbnail `#DCE1EA`.

### Layout
#### [MODIFY] [activity_profile.xml](file:///C:/Users/themb/OneDrive/Documents/SowetoConnect/app/src/main/res/layout/activity_profile.xml)
- Redesign layout to match "Your shelf" desktop web page spec translated to Android:
  - Top bar: accent square, "Your shelf", "New listing" button.
  - Headline: H1 ("14 things for sale." / "2 need you."), subtitle ("The rest are fine. Open a group only when you want to.").
  - Controls row: Segmented control ("Today", "All 14", "Paused 3") and search input ("Search your shelf").
  - Section 1: "Needs you" (2 items) with 2 rows (Walnut side table, Brass desk lamp) with urgent status and "Open" button.
  - Section 2: "Selling steadily" (5 items) with "Show 4 more" button.
  - Paused Fold: Collapsed card ("Paused · 3" / "Hidden from buyers. Nothing to do.") with "Expand" button.
  - End-of-list Marker: "That's your whole shelf." / "Next check-in at 5:00 pm."

### Activity
#### [MODIFY] [ProfileActivity.java](file:///C:/Users/themb/OneDrive/Documents/SowetoConnect/app/src/main/java/com/example/sowetomarketplace/ProfileActivity.java)
- Update click listeners for "New listing" (opens `AddProductDialog`), segmented control segments, search input, and "Open" / "Show more" / "Expand" actions.

## Verification Plan

### Automated Tests
- Run Gradle build (`app:assembleDebug`) to verify compilation and resource correctness.

### Manual Verification
- Tap Profile tab in app and verify that the calm seller dashboard "Your shelf" renders accurately according to specifications.
