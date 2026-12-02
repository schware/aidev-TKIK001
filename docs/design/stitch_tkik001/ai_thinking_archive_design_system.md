---
name: "Cobalt Archive"
description: "Crisp, technical mineral-and-cobalt design system for AI Thinking Archive v0.9.1 — a personal Markdown knowledge archive with explicit public/private boundaries."
---

## Overview

Cobalt Archive is a calm, precision-crafted design system built for a single-owner personal Markdown thinking archive (`AI Thinking Archive v0.9.1`). It balances the editorial clarity of a distraction-free reader with the structural rigor of a developer tool. Instead of dark-mode neon or cluttered multi-panel dashboards, it relies on cool mineral paper surfaces, deep cobalt primary actions, amber highlights for public/warning states, and crisp monospace metadata.

## Colors

The palette pairs cool mineral-tinted surfaces with a deep Cobalt primary (`#0037B0` / `#1D4ED8`) and warm Amber accents (`#904D00` / `#D97707`). Semantic state colors (`success`, `warning`, `error`) are reserved strictly for document scope (`public` vs `private`), Git/Index health (`INDEX_DIRTY`, `GIT_DIRTY`, `RECONCILE_REQUIRED`), and validation feedback.

```yaml
colors:
  accent: "#D97707"
  success: "#15803D"
  on-success: "#FFFFFF"
  success-container: "#DCFCE7"
  on-success-container: "#14532D"
  warning: "#B45309"
  on-warning: "#FFFFFF"
  warning-container: "#FEF3C7"
  on-warning-container: "#78350F"
  light:
    primary: "#0037B0"
    on-primary: "#FFFFFF"
    primary-container: "#1D4ED8"
    on-primary-container: "#FFFFFF"
    secondary: "#904D00"
    on-secondary: "#FFFFFF"
    secondary-container: "#FFDCC3"
    on-secondary-container: "#4D2600"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#FAF8FF"
    on-background: "#1A1B23"
    surface: "#FAF8FF"
    surface-dim: "#D9D9E5"
    surface-bright: "#FAF8FF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F3F2FE"
    surface-container: "#EDEDF9"
    surface-container-high: "#E8E7F3"
    surface-container-highest: "#E2E1ED"
    on-surface: "#1A1B23"
    surface-variant: "#E0E1F4"
    on-surface-variant: "#434655"
    outline: "#5D5F6E"
    outline-variant: "#C4C5D7"
    inverse-surface: "#2E3039"
    inverse-on-surface: "#F0F0FB"
```

## Typography

A technical geometric pairing anchors the hierarchy: **Space Grotesk** for display and section headings, **Instrument Sans** for clean UI labels and readable prose, and **Space Mono** for UUIDs, Front Matter YAML, SQL blocks, timestamps, and system status codes.

```yaml
typography:
  display-lg:
    fontFamily: "Space Grotesk"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 44px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Space Grotesk"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Space Grotesk"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Space Grotesk"
    fontSize: 22px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.15px
  title-lg:
    fontFamily: "Space Grotesk"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0px
  title-md:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 26px
    letterSpacing: 0px
  body-md:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 22px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Instrument Sans"
    fontSize: 13px
    fontWeight: 400
    lineHeight: 18px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Instrument Sans"
    fontSize: 11px
    fontWeight: 600
    lineHeight: 14px
    letterSpacing: 0.3px
  mono-md:
    fontFamily: "Space Mono"
    fontSize: 13px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "Space Mono"
    fontSize: 11px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Desktop-first split master-detail workspace and centered editorial reader (`max-w-[1440px]` for workspace/admin shells, `max-w-[760px]` for public reading prose). Built on a strict 4px/8px grid with generous archival breathing room.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 48px
  page-margin: 24px
```

## Elevation & Depth

Tonal layering combined with 1px hairline borders (`outline-variant`) replaces heavy drop shadows. Elevated cards sit on `surface-container-lowest` (`#FFFFFF`) over `surface` (`#FAF8FF`) or `surface-container-low` (`#F3F2FE`) rails. Modals use a clean scrim (`scrim/40`) and crisp 1px border without backdrop blur.

## Shapes

Precision Soft geometry: `6px` (`sm`) for buttons, inputs, and tags; `8px` (`DEFAULT`) for document cards and panels; `12px` (`md`) for confirmation modals and code blocks; `9999px` (`full`) for status dots and filter pills.

```yaml
rounded:
  sm: 6px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  full: 9999px
```

## Motion & Micro-interaction

Quick, understated, mechanical feedback. Interactive hover and chip-filter transitions resolve in 120ms (`ease-out`), while confirmation modals enter in 200ms with deceleration.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 200ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
```

## Voice & Content Strategy

- **Tone:** Direct, technical, calm, and transparent. Korean UI copy with exact domain terms (`비공개`, `공개`, `보관`, `Re-index`, `Front Matter`, `thought`, `design`, `decision`, `query`).
- **Scope Clarity:** Always distinguish `private` (소유자 전용) from `public` (비로그인 읽기 허용) using both color, icon (`lock` vs `public`), and explicit text label.
- **Action Labels:** Verb-object labels (`새 문서 작성`, `문서 공개하기`, `공개 해제`, `보관하기`, `Re-index 실행`).
- **Timestamps & IDs:** UTC ISO-8601 or `YYYY-MM-DD HH:mm` in `Space Mono` with `tabular-nums`; UUIDs displayed cleanly in monospace.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Modal** → `@components/modal.html` — `modal-standard`, `modal-alert`, `modal-drawer`
