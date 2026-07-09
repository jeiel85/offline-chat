# Offline Mesh Chat Design System

## 1. Atmosphere & Identity

Offline Mesh Chat feels like a field-ready secure console: calm, dark, technical, and trustworthy. The signature visual is an emerald relay path crossing matte graphite surfaces, making the local peer-to-peer network feel physical without looking like generic cyber art.

## 2. Color

### Palette

| Role | Token | Light | Dark | Usage |
|------|-------|-------|------|-------|
| Surface/primary | --surface-primary | #F7F8F3 | #090D0C | Main page canvas |
| Surface/secondary | --surface-secondary | #E7ECE5 | #111817 | Section bands and quiet panels |
| Surface/elevated | --surface-elevated | #FFFFFF | #17211E | Repeated cards and callouts |
| Text/primary | --text-primary | #10201B | #F2FFF8 | Main headings and body |
| Text/secondary | --text-secondary | #4D635B | #A8BDB4 | Supporting copy |
| Text/tertiary | --text-tertiary | #6B7D76 | #6F837A | Labels and fine print |
| Border/default | --border-default | #C9D5CF | #263A34 | Card and section outlines |
| Border/subtle | --border-subtle | #E0E8E3 | #1A2925 | Low-emphasis separators |
| Accent/primary | --accent-primary | #008A5A | #42E6A4 | Primary CTA, focus, signal lines |
| Accent/hover | --accent-hover | #006D48 | #74F2BD | Interactive hover |
| Accent/secondary | --accent-secondary | #285F9E | #8CBFFF | Telemetry and network context |
| Status/success | --status-success | #168250 | #52E3A0 | Connection state |
| Status/warning | --status-warning | #8A5A00 | #FFD180 | Permission and beta notes |
| Status/error | --status-error | #B3261E | #FFB4AB | Failure states |

### Rules

- Emerald is a signal and interaction color, not a decorative fill.
- Blue appears only for telemetry and network context.
- Raw color values in landing code should map to these tokens.

## 3. Typography

### Scale

| Level | Size | Weight | Line Height | Tracking | Usage |
|-------|------|--------|-------------|----------|-------|
| Display | 68px | 650 | 1.02 | 0 | Desktop hero |
| H1 | 48px | 650 | 1.08 | 0 | Section lead |
| H2 | 34px | 620 | 1.16 | 0 | Section headings |
| H3 | 22px | 620 | 1.28 | 0 | Card titles |
| Body/lg | 19px | 400 | 1.6 | 0 | Lead paragraphs |
| Body | 16px | 400 | 1.65 | 0 | Default text |
| Body/sm | 14px | 400 | 1.55 | 0 | Secondary text |
| Caption | 12px | 600 | 1.4 | 0 | Labels and metadata |

### Font Stack

- Primary: Aptos, Segoe UI, system-ui, sans-serif
- Mono: Cascadia Mono, Consolas, monospace

### Rules

- Mobile display type steps down at explicit media breakpoints, never viewport scaling.
- No negative letter spacing.
- Body copy stays at or above 14px.

## 4. Spacing & Layout

### Base Unit

All spacing derives from a base of 4px.

| Token | Value | Usage |
|-------|-------|-------|
| --space-1 | 4px | Tight inline spacing |
| --space-2 | 8px | Icon to label, compact gaps |
| --space-3 | 12px | Form and tag padding |
| --space-4 | 16px | Card inner rhythm |
| --space-5 | 20px | Comfortable row spacing |
| --space-6 | 24px | Default card padding |
| --space-8 | 32px | Groups and grids |
| --space-10 | 40px | Section internals |
| --space-12 | 48px | Major cluster separation |
| --space-16 | 64px | Section vertical rhythm |
| --space-20 | 80px | Hero and CTA rhythm |

### Grid

- Max content width: 1160px
- Column system: 12-column desktop grid, single-column mobile stack
- Breakpoints: mobile below 720px, tablet 720px to 1023px, desktop 1024px and up

### Rules

- Page sections are full-width bands with constrained inner content.
- Cards are for repeated items only and use 8px radius.
- The first viewport must show the product identity and a hint of the next section.

## 5. Components

### Hero
- Structure: full-bleed image media, gradient overlay, nav, text group, CTA row, status rail
- Variants: landing hero only
- Spacing: --space-6 through --space-20
- States: links and buttons include hover, active, and focus-visible states
- Accessibility: text contrast remains readable over image overlay
- Motion: static by default; no decorative animation

### Button
- Structure: inline-flex anchor or button with label and optional SVG icon
- Variants: primary, secondary
- Spacing: --space-3 vertical, --space-5 horizontal
- States: default, hover, active, focus-visible, disabled
- Accessibility: visible focus ring and descriptive labels
- Motion: transform and color only, 180ms

### Signal Card
- Structure: repeated article with SVG icon, title, supporting copy
- Variants: feature, verification, repo
- Spacing: --space-5 and --space-6
- States: default and hover for linked cards
- Accessibility: headings are semantic, SVGs are decorative unless labelled
- Motion: subtle transform on interactive cards only

### Metric Strip
- Structure: compact list of repo and app facts
- Variants: hero status and verification row
- Spacing: --space-3 through --space-6
- States: static
- Accessibility: short text labels, no color-only meaning
- Motion: none

## 6. Motion & Interaction

### Timing

| Type | Duration | Easing | Usage |
|------|----------|--------|-------|
| Micro | 120ms | cubic-bezier(0.2, 0.8, 0.2, 1) | Button press |
| Standard | 180ms | cubic-bezier(0.2, 0.8, 0.2, 1) | Link and card hover |
| Emphasis | 420ms | cubic-bezier(0.16, 1, 0.3, 1) | Optional future page entry |

### Rules

- Only animate transform and opacity.
- Respect prefers-reduced-motion.
- No motion on non-interactive decorative objects.

## 7. Depth & Surface

### Strategy

Mixed: generated hero image provides cinematic depth; UI surfaces use tonal shift, thin borders, and restrained elevation.

| Level | Value | Usage |
|-------|-------|-------|
| Flat | background only | Page bands |
| Framed | 1px solid var(--border-default) | Cards and lists |
| Glow accent | 0 0 0 1px rgba(66,230,164,0.16), 0 18px 44px rgba(0,0,0,0.18) | Hero status and CTA focus |

### Rules

- Radius is 8px for cards, 999px for pills.
- Shadows are functional and sparse.
- No decorative orbs, bokeh blobs, or generic gradient hero art.
