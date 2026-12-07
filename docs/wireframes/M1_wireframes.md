# CampusFlow — Wireframes (Milestone 1)

Low-fidelity layout wireframes for the six Milestone 1 screens. They document structure
and hierarchy, not final pixels; the implemented screenshots in
`docs/screenshots/milestone-1/` show how these were realised.

Design tokens: primary `#2563EB`, background `#F8FAFC`, surface `#FFFFFF`,
text `#0F172A`, secondary `#475569`, border `#E2E8F0`, success `#15803D`,
warning `#B45309`, error `#DC2626`. Status is always a word, never colour alone.

---

## 1. Application shell

```
┌──────────────┬──────────────────────────────────────────────────────────────┐
│ CampusFlow   │  Screen heading                                              │
│ Academic org │  One-line description                                        │
├──────────────┤                                                              │
│ Home         │                                                              │
│ Dashboard    │                    screen content                            │
│ Coursework   │                                                              │
│ Modules      │                                                              │
│ Study Tasks  │                                                              │
│              │                                                              │
│              │                                                              │
│ Data saved   │                                                              │
│ ~/.campusflow│                                                              │
├──────────────┴──────────────────────────────────────────────────────────────┤
│ Ready                                                    [Undo]  [Redo]     │
└─────────────────────────────────────────────────────────────────────────────┘
```

Sidebar 220 px, selected item filled `#2563EB` with white bold text. Status bar keeps the
last operation message so every action has visible feedback.

---

## 2. Home

```
Welcome back                                             (H1, 22 pt bold)
6 assignments tracked · 2 due this week · 1 overdue       (13 pt secondary)

┌────────────────────┐ ┌────────────────────┐ ┌────────────────────┐
│ 11.5               │ │ 37.5               │ │ 1                  │
│ This week (hours)  │ │ This month (hours) │ │ Overdue            │
└────────────────────┘ └────────────────────┘ └────────────────────┘

┌──────────────────────────────────────────────────────────────────┐
│ Up next                                                          │
│ Database normalisation · CS5002NI              2026-12-10        │
│ Usability test plan · CS5002NI                 2026-12-13        │
│                                                                  │
│ [ Open dashboard ]                                               │
└──────────────────────────────────────────────────────────────────┘
```

---

## 3. Dashboard

```
Dashboard                                    Week 50 · live data
Everything on one screen: totals, workload and what is due next.

┌────────────┐ ┌────────────┐ ┌────────────┐
│ 6          │ │ 1          │ │ 1          │
│ Total cw   │ │ Submitted  │ │ Overdue    │
└────────────┘ └────────────┘ └────────────┘
┌────────────┐ ┌────────────┐ ┌────────────┐
│ 11.5       │ │ 37.5       │ │ 17%        │
│ Hrs/week   │ │ Hrs/month  │ │ Completion │
└────────────┘ └────────────┘ └────────────┘

┌──────────────────────────────────────────────────────────────────┐
│ Recently added                                       (from Queue)│
│ Usability test plan                                   CS5002NI   │
│ Agile reflection                                      CS5004NI   │
│ Network design lab                                    CS5001NI   │
│ ...                                                              │
│ Newest first · queue keeps the last 5                            │
└──────────────────────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────────────────────┐
│ Due next 14 days                                                 │
│ Title                 │ Module   │ Due                            │
│ Database normalisation│ CS5002NI │ 2026-12-10                     │
│ ...                                                              │
│ [ Manage coursework ]                                            │
└──────────────────────────────────────────────────────────────────┘
```

---

## 4. Coursework list

```
Coursework                                             6 record(s)
Create, read, update and delete your assignments.

┌────────────┬────────────┬──────────┬──────┬───────┬──────────────┐
│ Title      │ Module     │ Due      │Hours │Prio.  │ Status       │
├────────────┼────────────┼──────────┼──────┼───────┼──────────────┤
│ Systems…   │ CS5003NI   │ 2026-12-16│ 14.0│ High  │ In progress  │
│ Sort…      │ CS5003NI   │ 2026-12-05│  4.0│ Medium│ Not started  │
│ …          │            │          │      │       │              │
└────────────┴────────────┴──────────┴──────┴───────┴──────────────┘

[ Add coursework ]  [ Edit ]  [ Delete ]  [ Advance status ]
```

Overdue rows show the due date in `#DC2626`. Double-clicking a row opens the edit dialog.

---

## 5. Add / edit coursework dialog

```
┌──────────────────────────────────────────────┐
│ Add coursework                               │
├──────────────────────────────────────────────┤
│ Title        [_____________________________] │
│ Module       [ CS5003NI — Data Structures ▾] │
│ Description  [_____________________________] │
│              [_____________________________] │
│ Due date     [ 2026-12-18 ]  yyyy-MM-dd      │
│ Hours        [ 4.5       ]  study hours      │
│ Priority     [ Medium ▾ ]                    │
│ Status       [ Not started ▾ ]               │
│ ⚠ error message appears here, inline         │
├──────────────────────────────────────────────┤
│                        [ Cancel ] [ Save ]   │
└──────────────────────────────────────────────┘
```

A validation failure keeps the dialog open with the typed values intact and the message
directly above the buttons.

---

## 6. Modules

```
Modules
Your modules, which act as coursework categories. Codes must be unique.

┌────────────┬──────────────────────────────────────┬─────────┬───────────┐
│ Code       │ Name                                 │ Credits │ Coursework│
├────────────┼──────────────────────────────────────┼─────────┼───────────┤
│ CS5001NI   │ Computer Networks                    │ 20      │ 1         │
│ CS5002NI   │ Database Systems                     │ 20      │ 2         │
│ CS5003NI   │ Data Structures and Specialist Prog. │ 20      │ 2         │
└────────────┴──────────────────────────────────────┴─────────┴───────────┘

┌───────────────────────────────────────────────────────────────────────┐
│ Module details                                                        │
│ Code [______]  Name [_______________________]  Credits [____]          │
│ [ Add module ] [ Save changes ] [ Clear ] [ Delete ]   message        │
└───────────────────────────────────────────────────────────────────────┘
```

Selecting a row loads it into the form. Delete is refused, with a message, while
coursework still uses that module.

---

## 7. Study tasks

```
Study tasks
Break each assignment into small steps and tick them off.

Coursework [ Systems report (CS5003NI) ▾ ]        1 of 3 done

┌──────────────────────────────────────────────────────────────────┐
│ [x]  Draft the introduction                                      │
│ [ ]  Collect evidence screenshots                                │
│ [ ]  Proof-read section 6                                        │
└──────────────────────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────────────────────┐
│ New task [_________________________] [ Add task ] [ Toggle done ]│
│ [ Delete task ]                                        message   │
└──────────────────────────────────────────────────────────────────┘
```
