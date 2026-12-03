/**
 * The single source of "which dashboard widgets this console renders".
 *
 * Three consumers read this list: the viewer (which component to mount), the
 * designer palette (what can be added) and `doc/widgets.md`, which is generated
 * from it by `script/check/widgets.sh`. Keeping one list is the point: a widget
 * that is silently missing used to look exactly like a widget with no data.
 *
 * `typeFullFqn` is matched by prefix, because dashboards store deeper names for
 * the same widget (for example `system.cards.entities_table`).
 */
import type { Component } from 'vue';

import AlarmsTable from './widgets/alarms-table.vue';
import EntitiesTable from './widgets/entities-table.vue';
import LineChart from './widgets/line-chart.vue';
import MapWidget from './widgets/map-widget.vue';
import UnsupportedWidget from './widgets/unsupported-widget.vue';

/** `full` renders the data, `degraded` renders a reduced version, `none` nothing. */
export type WidgetSupport = 'degraded' | 'full' | 'none';

export interface WidgetSupportEntry {
  /** Shown in the designer palette; false for widgets that need a richer editor. */
  addable: boolean;
  component: Component;
  /** Data keys a newly added widget starts with. */
  defaultKeys: string[];
  defaultSize: { sizeX: number; sizeY: number };
  label: string;
  /** What is missing or different, or why it is not rendered at all. */
  note: string;
  support: WidgetSupport;
  typeFullFqn: string;
}

export const WIDGET_SUPPORT: WidgetSupportEntry[] = [
  {
    addable: true,
    component: EntitiesTable,
    defaultKeys: ['temperature'],
    defaultSize: { sizeX: 12, sizeY: 8 },
    label: 'Entities table',
    note: 'Latest values of the entities behind an alias; live through the telemetry subscription. No click-through to the entity page yet.',
    support: 'full',
    typeFullFqn: 'system.cards.entities_table',
  },
  {
    addable: true,
    component: LineChart,
    defaultKeys: ['temperature'],
    defaultSize: { sizeX: 12, sizeY: 8 },
    label: 'Time series chart',
    note: 'Hand-drawn SVG chart that appends the pushed points. No aggregation settings and no zoom.',
    support: 'degraded',
    typeFullFqn: 'system.time_series_chart',
  },
  {
    addable: true,
    component: AlarmsTable,
    defaultKeys: [],
    defaultSize: { sizeX: 12, sizeY: 6 },
    label: 'Alarms table',
    note: 'Newest alarms of the dashboard entities, pushed over the ALARM_DATA WebSocket subscription (a 60 s REST reload stays as a safety net). No severity or status columns beyond the four shown, and no inline acknowledge.',
    support: 'degraded',
    typeFullFqn: 'system.alarm_widgets.alarms_table',
  },
  {
    addable: true,
    component: MapWidget,
    defaultKeys: ['latitude', 'longitude'],
    defaultSize: { sizeX: 12, sizeY: 8 },
    label: 'Map',
    note: 'Markers from the latitude/longitude keys, read as shared attributes first and latest telemetry second. No base map tiles, so it is a coordinate list rather than a map.',
    support: 'degraded',
    typeFullFqn: 'system.map',
  },
  {
    addable: false,
    component: UnsupportedWidget,
    defaultKeys: ['temperature'],
    defaultSize: { sizeX: 12, sizeY: 8 },
    label: 'Timeseries table',
    note: 'Paged history of one key per entity. Not rendered: the entity table beside it shows only the latest values, and a history table would need the paging the viewer does not have.',
    support: 'none',
    typeFullFqn: 'system.cards.timeseries_table',
  },
  {
    addable: false,
    component: UnsupportedWidget,
    defaultKeys: [],
    defaultSize: { sizeX: 6, sizeY: 4 },
    label: 'HTML value card',
    note: 'Renders an HTML template filled with the latest values. Not rendered: the console has no template renderer, and adding one needs a sanitising decision first.',
    support: 'none',
    typeFullFqn: 'system.cards.html_value_card',
  },
  {
    addable: false,
    component: UnsupportedWidget,
    defaultKeys: [
      'temperatureAlarmFlag',
      'temperatureAlarmThreshold',
      'humidityAlarmFlag',
      'humidityAlarmThreshold',
    ],
    defaultSize: { sizeX: 12, sizeY: 6 },
    label: 'Update multiple attributes',
    note: 'Writes shared attributes back to the entity; the console has no attribute write form yet.',
    support: 'none',
    typeFullFqn: 'system.input_widgets.update_multiple_attributes',
  },
];

export const UNKNOWN_WIDGET_NOTE =
  'No renderer for this widget type. Add it to widget-support.ts (and then it appears in this list and in the designer palette).';

export function resolveWidgetSupport(typeFullFqn: string): WidgetSupportEntry {
  return (
    WIDGET_SUPPORT.find((entry) => typeFullFqn.startsWith(entry.typeFullFqn)) ?? {
      addable: false,
      component: UnsupportedWidget,
      defaultKeys: [],
      defaultSize: { sizeX: 12, sizeY: 6 },
      label: typeFullFqn || 'Unknown widget',
      note: UNKNOWN_WIDGET_NOTE,
      support: 'none',
      typeFullFqn,
    }
  );
}
