# Fix log

One entry per bug fixed: what happened, why, and the rule it teaches.

## 2026-11-21: The remove alert named Orchard's own widgets ""
Removing a Clock or Calendar widget (S-025, S-026), or a stack showing one, asked "Remove “” Widget?". The alert
looked the name up among the installed apps by the widget's provider, and Orchard's own widgets have none.
Fixed by naming it with `widgetLabel`, the function the label under the widget already used.
Rule: one function names a thing for every surface; a second lookup drifts the day a new kind of thing comes.
