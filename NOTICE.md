# Notices

Fintracker's own code is under the MIT License (`LICENSE`). Third-party
material committed to this repository:

| Path | What | Licence |
|---|---|---|
| `backend/src/main/java/me/t0fig/fintracker/model/repetition/`, `model/Repetition.java` | The recurring-transaction model, adapted from BudgetMaster | MIT, below |
| `backend/src/main/resources/fonts/` | Noto Sans, embedded in the PDF reports | SIL Open Font License 1.1, `OFL.txt` in that folder |
| `volumes/keycloak/themes/fintracker/` | The sign-in theme: two templates modified from Keycloak, the Inter typeface and two Lucide icons | Apache License 2.0, SIL Open Font License 1.1 and ISC; see `NOTICE.md` in that folder |

Dependencies are not committed. They come from Maven Central and npm under
their own licences:

- The running app lists the licences of the code bundled into its pages at
  `/third-party-licenses.md`.
- The API image keeps each library's licence files inside its jar, and the
  Java runtime's notices in `/opt/java/legal`.
- The PDF report is rendered by Flying Saucer and OpenPDF, used unmodified
  under the LGPL.

## BudgetMaster

The recurring-transaction model (a repetition with its frequency and end
rule, and how its dates are worked out) was adapted from BudgetMaster,
<https://github.com/deadlocker8/BudgetMaster>, under the MIT License:

```
MIT License

Copyright (c) 2017 Robert Goldmann

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
