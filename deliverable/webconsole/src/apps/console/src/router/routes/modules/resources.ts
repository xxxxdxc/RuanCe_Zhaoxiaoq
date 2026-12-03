import type { RouteRecordRaw } from 'vue-router';

import { Authority } from '#/enums';
import { $t } from '#/locales';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
      icon: 'lucide:folder',
      order: 40,
      title: $t('console.menu.resources'),
    },
    name: 'Resources',
    path: '/resources',
    // 资源目录,后续图片库 / SCADA 符号 / JavaScript 库 / 资源库等作为子项追加
    children: [
      {
        meta: {
          authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
          icon: 'lucide:layout-grid',
          title: $t('console.menu.widgetsLibrary'),
        },
        name: 'WidgetsLibrary',
        path: 'widgets-library',
        // 部件库为单一菜单项,点击默认进入「部件」;部件/部件包通过页面内 Segmented 切换
        redirect: '/resources/widgets-library/widget-types',
        children: [
          {
            meta: {
              authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
              activePath: '/resources/widgets-library',
              icon: 'lucide:layout-grid',
              hideInMenu: true,
              pageKey: 'resources/widgets-library',
              title: $t('console.menu.widgetTypes'),
            },
            name: 'WidgetType',
            path: 'widget-types',
            component: () => import('#/views/console/widget-type/list.vue'),
          },
          {
            meta: {
              authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
              activePath: '/resources/widgets-library',
              icon: 'lucide:layout-grid',
              hideInMenu: true,
              pageKey: 'resources/widgets-library',
              title: $t('console.menu.widgetsBundle'),
            },
            name: 'WidgetsBundle',
            path: 'widgets-bundles',
            component: () => import('#/views/console/widgets-bundle/list.vue'),
          },
        ],
      },
      {
        meta: {
          authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
          icon: 'lucide:image',
          title: $t('console.menu.images'),
        },
        name: 'Images',
        path: 'images',
        component: () => import('#/views/console/image/list.vue'),
      },
      {
        meta: {
          authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
          icon: 'lucide:shapes',
          title: $t('console.menu.scadaSymbols'),
        },
        name: 'ScadaSymbols',
        path: 'scada-symbols',
        component: () => import('#/views/console/scada-symbol/list.vue'),
      },
      {
        meta: {
          authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
          icon: 'lucide:braces',
          title: $t('console.menu.javascriptLibrary'),
        },
        name: 'JavascriptLibrary',
        path: 'javascript-library',
        component: () => import('#/views/console/javascript-library/list.vue'),
      },
      {
        meta: {
          authority: [Authority.SYS_ADMIN, Authority.TENANT_ADMIN],
          icon: 'lucide:library',
          title: $t('console.menu.resourceLibrary'),
        },
        name: 'ResourceLibrary',
        path: 'resources-library',
        component: () => import('#/views/console/resource-library/list.vue'),
      },
    ],
  },
];

export default routes;
