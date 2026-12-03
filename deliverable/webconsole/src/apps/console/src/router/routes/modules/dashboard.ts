import type { RouteRecordRaw } from 'vue-router';

import { Authority } from '#/enums';
import { $t } from '#/locales';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      authority: [Authority.TENANT_ADMIN, Authority.CUSTOMER_USER],
      icon: 'lucide:layout-dashboard',
      order: 9,
      title: $t('console.menu.dashboard'),
    },
    name: 'Dashboards',
    path: '/dashboards',
    component: () => import('#/views/console/dashboard/list.vue'),
  },
  {
    meta: {
      authority: [Authority.TENANT_ADMIN, Authority.CUSTOMER_USER],
      hideInMenu: true,
      title: $t('console.menu.dashboard'),
    },
    name: 'DashboardViewer',
    path: '/dashboards/:dashboardId',
    component: () => import('#/views/console/dashboard/viewer/index.vue'),
  },
  {
    meta: {
      authority: [Authority.TENANT_ADMIN, Authority.CUSTOMER_USER],
      hideInMenu: true,
      title: $t('console.menu.dashboard'),
    },
    name: 'DashboardDesigner',
    path: '/dashboards/:dashboardId/designer',
    component: () => import('#/views/console/dashboard/designer/index.vue'),
  },
];

export default routes;
