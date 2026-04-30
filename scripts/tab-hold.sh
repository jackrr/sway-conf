#!/usr/bin/env bash
# mod+Tab: tap = workspace back-and-forth, hold = window switcher
set -euo pipefail

PIDFILE="/tmp/sway-tab-hold.$UID.pid"
HOLD_MS=100  # milliseconds before it counts as "hold"

case "${1:-}" in
  press)
    # Schedule the "hold" action; if released quickly, we'll kill this.
    (
      sleep "$(awk "BEGIN{print $HOLD_MS/1000}")"
      # Hold threshold reached — mark as fired so release becomes a no-op
      rm -f "$PIDFILE"

      # Gather windows: id \t workspace \t app \t title
      mapfile -t entries < <(swaymsg -t get_tree | jq -r '
        [.. | objects | select(.type=="workspace")] as $wss
        | $wss[]
        | .name as $ws
        | [.. | objects | select(.type=="con" and .name and (.app_id or .window_properties.class))][]
        | "\(.id)\t\($ws)\t\(.app_id // .window_properties.class)\t\(.name)"
      ')
      [[ ${#entries[@]} -eq 0 ]] && exit 0

      ids=()
      display=()
      for e in "${entries[@]}"; do
        ids+=("${e%%$'\t'*}")
        display+=("${e#*$'\t'}")
      done

      # Align columns with a 2-space gap; rofi will match on this visible text
      aligned=$(printf '%s\n' "${display[@]}" | column -t -s $'\t' -o '  ')

      idx=$(printf '%s\n' "$aligned" | rofi -dmenu -i -p "window" -format i) || exit 0
      [[ -n "$idx" ]] && swaymsg "[con_id=${ids[$idx]}] focus"
    ) &
    echo $! > "$PIDFILE"
    ;;
  release)
    if [[ -f "$PIDFILE" ]]; then
      pid=$(cat "$PIDFILE")
      if kill -0 "$pid" 2>/dev/null; then
        # Still waiting → it was a tap. Cancel hold, do quick action.
        kill "$pid" 2>/dev/null || true
        rm -f "$PIDFILE"
        swaymsg workspace back_and_forth
      fi
      # else: hold already fired, do nothing
    fi
    ;;
esac
