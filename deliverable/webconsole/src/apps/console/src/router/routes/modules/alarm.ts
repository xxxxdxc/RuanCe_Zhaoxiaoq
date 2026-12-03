import type { RouteRecordRaw } from 'vue-router';

import { Authority } from '#/enums';
import { $t } from '#/locales';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      authority: [Authority.TENANT_ADMIN, Authority.CUSTOMER_USER],
      icon: 'lucide:bell-ring',
      order: 8,
      title: $t('console.menu.alarm'),
    },
    name: 'Alarms',
    path: '/alarms',
    // 单一菜单项「报警」:两子路由 hideInMenu,菜单折叠成一项,页内用 Segmented 切换
    redirect: '/alarms/alarms',
    children: [
      {
        meta: {
          activePath: '/alarms',
          authority: [Authority.TENANT_ADMIN, Authority.CUSTOMER_USER],
          hideInMenu: true,
          icon: 'lucide:bell-ring',
          pageKey: 'alarms',
          title: $t('console.menu.alarmList'),
        },
        name: 'AlarmList',
        path: 'alarms',
        component: () => import('#/views/console/alarm/list.vue'),
      },
      {
        meta: {
          activePath: '/alarms',
          authority: [Authority.TENANT_ADMIN],
          hideInMenu: true,
          icon: 'lucide:list-checks',
          title: $t('console.menu.alarmRule'),
        },
        name: 'AlarmRule',
        path: 'alarm-rules',
        redirect: { name: 'AlarmRuleList' },
        children: [
          {
            name: 'AlarmRuleList',
            path: '',
            component: () => import('#/views/console/alarm-rule/list.vue'),
            meta: {
              authority: [Authority.TENANT_ADMIN],
              activePath: '/alarms',
              hideInMenu: true,
              hideInBreadcrumb: true,
              pageKey: 'alarms',
              title: $t('console.menu.alarmRule'),
            },
          },
          {
            name: 'AlarmRuleDetail',
            path: ':alarmRuleId',
            component: () => import('#/views/console/alarm-rule/detail.vue'),
            meta: {
              authority: [Authority.TENANT_ADMIN],
              activePath: '/alarms',
              hideInMenu: true,
              title: $t('alarm-rule.detail.title'),
            },
          },
        ],
      },
    ],
  },
];

export default routes;
