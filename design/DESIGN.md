# Cashflow design system

**Subject:** a personal money ledger for one Indian user, used daily across several workplaces.
**Primary job:** see what you have right now in this workplace, and log money in or out in a few taps.

## Where the identity comes from: the bahi-khata
Before apps, Indian money was tracked in the *bahi-khata*: a cloth-bound ledger in deep red,
tied with a turmeric-yellow thread. That object is Cashflow's palette and attitude: a serious,
private book of accounts that belongs to you. It also keeps Cashflow away from the colours the
big payment apps already use (GPay/Paytm blue, PhonePe/slice purple, Navi/Groww green).

## Colour
| Token | Hex | Use |
|---|---|---|
| Khata | `#8F1D2C` | Brand: icon, loading screen, primary buttons, focus. Never used to mean "negative". |
| Haldi | `#E8A33D` | The thread: logo dot, pending/outstanding fills. A fill only, never text on white. |
| Ink | `#1F1A1B` | Text and expense amounts (shown with a minus sign, not in red). |
| Paper | `#FFFFFF` | Screens and sheets. |
| Slate | `#F3F3F5` | Grouped sections and inputs. |
| Leaf | `#1E7A4C` | Income and settled amounts. |
| Alarm | `#C62828` | Errors only. |

Expenses are ink with a minus sign, not red. In a ledger most rows are spending, and a screen of
red reads as alarm. Green marks money coming in; red is kept for real errors.

## Type
- **Anek Latin**, from the Indian foundry Ek Type, which draws a proper ₹. One family, with weight
  setting the contrast and a wider cut (width 112) for large amounts. Bundled; see `fonts/README.md`.
- Row-size amounts keep the ₹ on the baseline; only display sizes (32sp and up) raise it.
- Scale (sp): 56 balance · 28 screen title · 20 section · 16 body · 14 secondary · 12 caption.
  Body line-height 1.45. Large numerals tracked −2%. Lists use tabular figures so amounts line up.

## Shape and depth
Corner radius follows hierarchy: hero balance 28dp, grouped sections 20dp, inputs 14dp, buttons and chips fully rounded.
No drop shadows. Depth comes from Paper on Slate.

## Layout
Left-aligned, 20dp side gutter, 8dp grid. Amounts align to the right edge of rows.
```
┌──────────────────────────┐
│ Personal ▾               │  workplace switcher, top left
│                          │
│ ₹1,24,560.50             │  the balance: the one loud element
│ Available                │
│                          │
│ [ + Expense ] [ + Income]│  pill buttons
│ ┌──────────────────────┐ │
│ │ Swiggy        −₹486  │ │  grouped rows on Slate
│ │ Salary     +₹62,000  │ │
│ └──────────────────────┘ │
└──────────────────────────┘
```

## The one memorable thing
The **amount**. The ₹ sign is set small and raised, the rupees large, and the paise small and
dimmed: ₹**1,24,560**.50. Every amount in the app uses this treatment at different sizes. Everything
else stays quiet.

## Motion
One orchestrated moment: on launch, the khata ring draws itself and the haldi dot flows out
through its gap (cash leaving, then coming back while the app loads). Everything else moves
only in response to a tap (sheets opening, a row confirming). Reduced-motion settings skip it.

## Logo
An open coin: a thick ring broken on the right like a **C**, with a haldi dot that has just flowed out
through the gap. It works as a monochrome themed icon. See `logo.svg`.

## Review against generic defaults
- First instinct was deep indigo with a marigold accent. On review that is a near-black base with one
  bright accent (a stock look) and close to Flipkart's blue and yellow. Replaced with khata red and haldi,
  which come from the subject itself.
- Considered red for expenses (the fintech default). Rejected because it clashes with a red brand and
  makes a normal day of spending look like an alarm.
- Avoided: cream backgrounds, ALL-CAPS eyebrow labels, middle-dot meta strings, identical shadowed
  cards, gradient washes, and a monospace face for numbers.
