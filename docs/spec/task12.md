# Task 12 — Spend summary (vehicle tab and whole garage)

**Goal:** the **Spend** tab shows the yearly total, the split by category and by month for one vehicle. The **Garage spending** screen shows the year's total across all vehicles, split by vehicle and by category. There is no "who paid" breakdown anywhere.
**Read first:** `app/.../ui/vehicle/VehicleDetailScreen.kt`, `ui/vehicle/logs/LogsViewModel.kt` (for the pattern), `ui/TestTags.kt`, `ui/format/Labels.kt`, domain `logic/SpendCalculator.kt`, `usecase/ObserveGarageSpendUseCase.kt` (signatures).
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`
**No chart library.** Draw the bars with plain `Box`es.

## 1. Test tags (add)
`SPEND_YEAR, SPEND_YEAR_PREV, SPEND_YEAR_NEXT, SPEND_TOTAL, SPEND_BY_CATEGORY, SPEND_BY_MONTH, GS_TOTAL, GS_BY_VEHICLE`

## 2. Shared spend UI (`ui/spend/SpendComponents.kt`), reused by both screens
- **`YearSelector(year, years: List<Int>, onChange)`:** a centered row with an `IconButton` ChevronLeft (tag `SPEND_YEAR_PREV`, goes to an older year, disabled at the oldest), the year text in `titleMedium` (tag `SPEND_YEAR`), and ChevronRight (tag `SPEND_YEAR_NEXT`, disabled at the newest).
- **`TotalCard(label, totalPaise, sub: String, tag)`:** a VmCard with the label in `labelLarge` `onSurfaceVariant`, `Money.format(total)` in `displaySmall` + `NumberStyle`, and the sub text in `bodySmall` (e.g. "12 entries").
- **`BarRow(icon: ImageVector?, label, sublabel: String?, amountPaise, fraction: Float)`:**
  - Top line: the icon (18 dp `onSurfaceVariant`), the label (`bodyMedium`), then the amount at the end (`bodyMedium` + `NumberStyle`).
  - Below it: a 6 dp tall track (`surfaceContainerHighest`, fully rounded) holding a fill of width `fraction` in `primary`.
  - A zero amount is drawn in `onSurfaceVariant` with an empty track.
- **`MonthBars(byMonth: List<Long>, highlightMonth: Int?, onSelect: (Int) -> Unit, selected: Int?)`:**
  - 12 columns of equal width with 4 dp gaps, chart height 120 dp.
  - Each bar's height is `value / max`, with a minimum of 2 dp when the value is > 0. Corners 4 dp on top.
  - Bar color `primary`. Unselected bars are `primary.copy(alpha = .45f)` when a month is selected.
  - Labels J F M A M J J A S O N D in `labelSmall` below.
  - Tapping a column selects it. Above the chart, a caption shows "Mar · ₹4,500" for the selected month, or "Tap a month" if none.
  - If every value is 0, show "No spending this year" instead of the bars.

## 3. Vehicle Spend tab (`ui/vehicle/spend/`)
**`SpendViewModel`** (SavedStateHandle → vehicleId, LogRepository, Clock):
- State `SpendUiState(isLoading, year: Int, years: List<Int>, summary: SpendSummary?, selectedMonth: Int?)`.
- `years = SpendCalculator.availableYears(logs, today.year)`. The default year is the current one.
- `summary = SpendCalculator.forVehicle(logs, year)`.
- `fun setYear(y)` (also clears `selectedMonth`), `fun selectMonth(m)`.

**UI** (scrolling column, 16 dp padding, 16 dp gaps):
1. `YearSelector`
2. `TotalCard("Spent in $year", total, "${entryCount} entries", tag SPEND_TOTAL)`
3. `SectionHeader("By category")`, then a VmCard (tag `SPEND_BY_CATEGORY`) with 4 `BarRow`s (category icon and label), `fraction = amount / maxCategoryAmount`.
4. `SectionHeader("By month")`, then a VmCard (tag `SPEND_BY_MONTH`) with `MonthBars`. Highlight the current month when `year` is the current year.

## 4. Garage spending screen (`ui/garagespend/`) for `GarageSpendRoute`
**`GarageSpendViewModel`** (ObserveGarageSpendUseCase, VehicleRepository, LogRepository, Clock):
- The selected year is a `MutableStateFlow(today.year)`. `summary = year.flatMapLatest { observeGarageSpend(it) }`.
- Years come from all logs: combine `observeMyVehicles` with each vehicle's `observeLogs` and use `SpendCalculator.availableYears`. If you need a helper, add a small `ObserveSpendYearsUseCase` in the domain, with a test.

**UI:** `VmTopBar("Spending", back)`, then a scrolling column:
1. `YearSelector`
2. `TotalCard("All vehicles in $year", total, "${entryCount} entries across ${byVehicle.size} vehicles", tag GS_TOTAL)`
3. `SectionHeader("By vehicle")`, then a VmCard (tag `GS_BY_VEHICLE`) with a `BarRow` per vehicle (category icon, name, reg number as sublabel). Tapping a row opens `VehicleDetailRoute(id, tab = 2)`.
4. `SectionHeader("By category")`, then a VmCard with 4 `BarRow`s.
5. Footer `bodySmall` `onSurfaceVariant`: "Totals include archived vehicles. Amounts come from logs."

## 5. Wire up
- `VehicleDetailScreen`: tab 2 → `SpendTab`.
- `MainNavHost`: `GarageSpendRoute` → the real screen.

## 6. Tests
- **`SpendViewModelTest`:** the default year is the current year; switching year changes the totals; the years list includes past years that have logs; selectMonth.
- **`GarageSpendViewModelTest`:** two vehicles total correctly; an empty garage shows ₹0 without crashing; changing the year re-queries.

## Verify
```bash
./gradlew test assembleDebug
scripts/emulators.sh && ./gradlew installDebug -PuseEmulator=true
```
As Test user A (recreate the data if the emulator was restarted):
1. On Test Swift, make sure there are at least 4 logs in different months this year. Add one with a date in **last year** (pick it in the date picker).
2. Spend tab → screenshot `spend_vehicle`. Tap a month bar → screenshot `spend_month_selected`. Previous year → screenshot `spend_prev_year`.
3. Add a log to Test Activa (₹1,200). Garage → spending icon → screenshot `spend_garage`.
4. Check by hand that the garage total equals the sum of the vehicles' totals. Write the numbers in the result file.

## Acceptance criteria
- [ ] The vehicle Spend tab shows the correct total, categories and months for the selected year.
- [ ] Garage spending shows the correct total, vehicles (sorted) and categories.
- [ ] No person-based breakdown anywhere.
- [ ] Unit tests pass. The screenshots listed above are committed.
