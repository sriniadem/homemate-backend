# HomeMate — UI/UX, Brand Identity and Design System
Version 1.0 | Homeowner MVP

## 1. Brand identity
Name: HomeMate (working name; trademark/domain clearance pending). Tagline: Your home. Your AI. Your peace of mind. Brand personality: calm, trustworthy, approachable, intelligent, practical. Use plain language, supportive guidance and restrained visual hierarchy. Logo direction: simple house motif with an intelligent-assistant accent; final vector artwork is not included.

## 2. Design tokens
| Token | Value |
|---|---|
| Primary | #146B53 |
| Mint accent | #B8E8CB |
| Dark text | #183C31 |
| Light background | #F6F8F7 |
| Dark background | #10241E |
| Light surface | #FFFFFF |
| Typography | Inter |
| Reference frame | 390 × 844 |
| Horizontal padding | 20 dp |
| Spacing | 4, 8, 12, 16, 20, 24, 32, 40, 48 dp |
| Card radius | 16 dp |
| Input/button radius | 12 dp |
| Primary button height | 52 dp |
| Minimum touch target | 48 × 48 dp |
| Icons | Lucide |
Use semantic success/warning/error colors with text and icons, never color alone. Proposed typography scale: 28/24 headings, 18 section titles, 16 body, 14 secondary, 12 captions. Validate contrast and dynamic type in both themes.

## 3. Information architecture
Bottom tabs: Home, Property, AI, Tasks, Expenses. Property switcher in relevant headers; notification inbox and settings accessible from Home. Property hub links to appliances, systems, warranties, documents and inspection reports. Authentication and onboarding outside tab navigation. Deep links must recheck session and property access.

## 4. Screen-by-screen specification
| Screen | Layout and content | Primary interaction / states |
|---|---|---|
| Splash | Centered logo, neutral background | Restore session; route to welcome or dashboard |
| Welcome | Brand, tagline, concise benefits | Get started / sign in |
| Sign up | Identity options, email, consent | Continue; verification and errors |
| Login/recovery | Managed authentication and recovery | Sign in; invalid/expired session feedback |
| Profile setup | Display name, preferences | Continue; skip optional fields |
| Add property | Name, type, address, timezone, optional purchase details | Save; validation; plan limit |
| Home | Property switcher, maintenance score, upcoming tasks, quick actions, expense/warranty summaries | Add appliance, upload inspection, ask AI; empty dashboard |
| Property hub | Property overview and inventory tiles | Navigate to systems, appliances, warranties, vault; edit/archive |
| Property edit | Prefilled property form | Save, conflict refresh, archive confirmation |
| Appliance list | Search, category filter, cards | Add; empty state; pagination |
| Appliance form | Name/category, brand/model/serial, dates, cost, notes | Save; optional fields; validation |
| Appliance detail | Equipment details, warranty, manual, history | Edit, add warranty, create task, retire |
| Warranty list | Active, expiring, expired, unknown groups | Filter and add |
| Warranty detail/form | Covered item, provider, policy, dates, coverage, document | Save/edit; expiry validation |
| Document vault | Category filters, file rows, upload status | Upload, search, preview |
| Upload document | Picker, title, category, progress | Upload; retry; scanning/rejected states |
| Document detail | Preview, metadata, version, actions | Download, analyze, delete confirmation |
| Inspection processing | Progress and status explanation | Leave screen safely; retry on failure |
| Inspection review | Findings grouped by severity, page references, editable suggestions | Accept/edit/reject; confirm selected tasks |
| Tasks | Upcoming/overdue/completed, list/calendar toggle | Filter, add, complete |
| Task detail/form | Title, due date, priority, recurrence, linked item, notes | Save/complete; completion history |
| AI assistant | Conversation, suggested prompts, composer, source cards | Ask; streaming, cancel/retry, action confirmation |
| AI history | Property-scoped conversation list | Resume/archive conversation |
| Expenses | Monthly/yearly totals, category chart, list | Filter, add expense |
| Expense form/detail | Amount, currency, date, category, vendor, receipt | Save/edit/delete; decimal validation |
| Notifications | Unread/read inbox, timestamps | Open related item, mark read |
| Settings | Profile, theme, notification preferences, privacy | Save preferences; sign out/delete account |
| Subscription | Plan comparison, current entitlement, price and renewal terms | Purchase/restore; pending/failure/success |

## 5. Core wireframes (text layout)
### Home
Header: My Home ▾ | Notifications | Profile
Maintenance score card → upcoming tasks → quick actions (Add appliance / Upload report / Ask AI) → warranties → expense summary → five-tab bar.
### Inspection review
Header + report title → processing summary → finding cards with severity, source page, recommendation and accept/edit/reject → sticky review/confirm button.
### AI assistant
Property header → suggested questions or message history → answer with sources → proposed action card → composer → tab bar. Never silently execute a suggested action.
### Tasks
Property header → list/calendar selector → overdue section → upcoming section → completion history → add task button → tab bar.
### Expenses
Property header → period selector → total and category breakdown → transaction list → add expense → tab bar.

## 6. Reusable components
AppHeader, PropertySwitcher, BottomTabs, PrimaryButton, TextField, SelectField, DateField, MoneyField, SearchBar, FilterChips, PropertyCard, ApplianceCard, WarrantyCard, DocumentRow, TaskCard, ExpenseRow, StatusLabel, EmptyState, Skeleton, ErrorState, ConfirmationSheet, SourceCard, AIMessage, ActionConfirmationCard, Paywall, Toast.

## 7. Interaction and accessibility
Use safe areas, keyboard avoidance, screen reader labels, visible focus, scalable text, contrast checks and reduced-motion support. Forms preserve unsaved input on recoverable errors. Disable duplicate submissions, show progress, map validation errors to fields. Destructive actions require confirmation. No cross-property cache flash. Online-first; cached read data only when available; AI/uploads/purchases require network. Do not imply maintenance score certifies safety.

## 8. Handoff and validation
React Native + Expo; shared theme tokens and reusable components; test small/large devices, light/dark mode, dynamic type, offline/error states and navigation. This Markdown is a reconstructed screen specification, not editable Figma frames or final logo assets. Additional typography and component naming are implementation proposals.
