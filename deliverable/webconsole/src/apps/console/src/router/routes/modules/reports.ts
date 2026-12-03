import type { RouteRecordRaw } from 'vue-router';

import { Authority } from '#/enums';
import { $t } from '#/locales';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      authority: [Authority.TENANT_ADMIN, Authority.CUSTOMER_USER],
      icon: 'lucide:file-text',
      order: 97,
      title: $t('console.menu.report'),
    },
    name: 'Reports',
    path: '/reports',
    component: () => import('#/views/console/report/list.vue'),
  },
];

export default routes;
