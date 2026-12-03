/**
 * Dashboard configuration shapes as stored by the core (`Dashboard.configuration`).
 *
 * Only the parts the viewer needs are typed; unknown keys stay in `extra` so a
 * dashboard saved by the ThingsBoard UI still loads.
 */
export interface WidgetLayout {
  col: number;
  row: number;
  sizeX: number;
  sizeY: number;
}

export interface DataKey {
  color?: string;
  decimals?: number;
  label?: string;
  name: string;
  settings?: Record<string, any>;
  type: string;
  units?: string;
}

export interface Datasource {
  dataKeys?: DataKey[];
  entityAliasId?: string;
  name?: string;
  type?: string;
}

export interface WidgetConfig {
  backgroundColor?: string;
  color?: string;
  datasources?: Datasource[];
  padding?: string;
  settings?: Record<string, any>;
  showTitle?: boolean;
  timewindow?: any;
  title?: string;
  useDashboardTimewindow?: boolean;
  [key: string]: any;
}

export interface DashboardWidget {
  config?: WidgetConfig;
  id: string;
  type?: string;
  typeFullFqn?: string;
}

export interface GridSettings {
  backgroundColor?: string;
  color?: string;
  columns?: number;
  margin?: number;
  mobileRowHeight?: number;
}

export interface DashboardState {
  layouts?: Record<string, { gridSettings?: GridSettings; widgets?: Record<string, WidgetLayout> }>;
  name: string;
  root?: boolean;
}

export interface EntityAliasFilter {
  defaultStateEntity?: any;
  deviceNameFilter?: string;
  deviceTypes?: string[];
  resolveMultiple?: boolean;
  singleEntity?: EntityIdRef;
  stateEntityParamName?: null | string;
  type: string;
}

export interface EntityAlias {
  alias: string;
  filter?: EntityAliasFilter;
  id: string;
}

export interface EntityIdRef {
  entityType: string;
  id: string;
}

export interface DashboardConfiguration {
  entityAliases?: Record<string, EntityAlias>;
  states?: Record<string, DashboardState>;
  timewindow?: any;
  widgets?: Record<string, DashboardWidget>;
  [key: string]: any;
}

export interface ResolvedEntity extends EntityIdRef {
  name: string;
}

export interface WindowOption {
  label: string;
  ms: number;
}
