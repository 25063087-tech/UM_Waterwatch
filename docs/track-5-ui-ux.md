# Track 5 UI and usability

## 6.2 Screen designs

| Screen | Primary path | Important states |
| --- | --- | --- |
| Login / Register / Reset | UM email → password → submit | Verification, invalid credentials, sending |
| Map | Browse sites or select a marker → Site details | Accessible site list, sites unavailable |
| Site details | Condition → weekly trends → photos → ecosystem → steward measurements | Missing assessment, empty weeks, unavailable site, demo data |
| Log observation | Site → seven picture choices → optional photo or note → submit | Unanswered differs from explicit negative |
| Log wildlife | Shared location → species tile → count → photo → submit | Missing location, invalid count |
| Report incident | Safety reminder → type, photo, location, description → submit | Missing evidence, save failure |
| My incidents | Incident list → status and detail | No incidents, pending, resolved |
| Events | Event details → register → QR check-in | Full event, already registered, check-in unavailable |
| Me | Activity summary → history → theme | Signed out, empty, loading, retry |
| Steward measurements | Site details → Add measurement → at least one result and kit or meter → save | Range error, permission error, pending confirmation |
| Admin | Incidents, Sites or Data → task → confirm | Restricted access, confirmation, failure |

Compose previews show the site page and the steward form. The table records intended flows for the remaining tracks. Figma frames are a separate design deliverable.

## 6.4 Colours and components

The light palette uses deep teal (#00695C) and water blue (#0277BD). The dark palette uses lighter teal and blue on #121212. The condition badges pair descriptive labels and distinct icons with green, amber, red or grey. Shared picture tiles expose single-selection state. The trend filter uses choice chips, and the measurement form uses the shared full-width action.

FR2.1 keeps the values in T6's schema: clear/brown/green/grey, clear/cloudy/murky, none/earthy/sewage/chemical, none/some/a lot and three explicit seen/not-seen pairs.

## 6.5 Accessibility and test hand-off

- TC-22: Switch between English and Malay, light and dark, then increase system font size. Check targets and read labels in TalkBack.
- TC-23: Open the same site from a map marker and Browse sites. Check condition labels, trend filters, charts with empty weeks and with zero reports, flagged data exclusion, and photos with missing URLs.
- TC-23 trend figures: For one emulator site, use three included observations in the current campus week: murky with litter and algae, cloudy with litter, and clear with litter. Add a fourth observation marked `flagged: true`. Verify litter is 3 of 3 (100%), cloudy or murky water is 2 of 3 (67%), and algae is 1 of 3 (33%). Add one clean observation to the previous campus week and leave the week before that empty. Verify the previous week shows 0 of 1 (0%) and the empty week shows “No observations”.
- TC-01 and TC-24: Check member, steward and admin with verified UM test identities. Use an active non-demo Firebase test site. Validate endpoints, blank optional measurements, and out-of-range input. Compare a confirmed save with a queued write. With the site page open on one device, use an admin on another to promote the member to steward. Verify Add measurement appears without reopening the page. Open the form, then restore the member role. Verify the form closes and the site details remain visible.

| Area | Before | Current change | Evidence to collect |
| --- | --- | --- | --- |
| Find a site | One test marker | Site markers and a labelled browse list | TalkBack and screenshots |
| Read the condition | No site detail | Status, reason and assessment count | Condition and missing-data screenshots |
| Interpret trends | No chart | Per-metric totals and percentages for eight weeks | Compare with seeded observations |
| Record a reading | No form | Separate gated form with units and limits | Roles and range-boundary checks |

For NFR1, run the agreed two rounds with Track 6 and capture participant completion time, success and SUS. Record observed problems and before/after screenshots after the sessions.
