/**
 * Reports (ReportController, ReportTemplateController under /api/v2 and /api).
 *
 * A report is a rendered document produced from a report template. The console can
 * list, download and delete stored documents, and it can render a *preview* from a
 * template with `POST /api/v2/report/test`, which is the same renderer the scheduled
 * job uses. Scheduling stored reports is still a gap (`doc/parity.md`).
 *
 * The shapes come from the generated OpenAPI declarations (`api/generated`), so a
 * renamed field on the server breaks the build here instead of silently rendering
 * an empty column.
 */
import type {
  PageDataReportInfo,
  ReportInfo,
  ReportTemplateInfo,
} from '#/api/generated/schema';
import type { PageLink } from '#/types/console';

import { apiCall, apiDownload, apiMultipart } from '#/api/generated/client';

export type Report = ReportInfo;
export type ReportPage = PageDataReportInfo;
export type ReportTemplate = ReportTemplateInfo;

/** GET /api/v2/reportInfos/all — `page`/`pageSize` are required by the spec. */
export function getReports(pageLink: PageLink) {
  return apiCall('get', '/api/v2/reportInfos/all', {
    query: {
      page: pageLink.page ?? 0,
      pageSize: pageLink.pageSize ?? 10,
      sortOrder: pageLink.sortOrder,
      sortProperty: pageLink.sortProperty,
      textSearch: pageLink.textSearch,
    },
  });
}

/** GET /api/reportTemplateInfos/all — the templates a report can be rendered from. */
export function getReportTemplates(pageLink: PageLink) {
  return apiCall('get', '/api/reportTemplateInfos/all', {
    query: {
      page: pageLink.page ?? 0,
      pageSize: pageLink.pageSize ?? 100,
      sortOrder: pageLink.sortOrder ?? 'DESC',
      // The endpoint only accepts these three sort keys.
      sortProperty: (pageLink.sortProperty ?? 'createdTime') as
        | 'createdTime'
        | 'name'
        | 'ownerName',
      textSearch: pageLink.textSearch,
    },
  });
}

/** GET /api/v2/report/{reportId}/download — the spec marks the body as binary. */
export async function downloadReport(reportId: string, name: string) {
  const blob = await apiDownload('get', '/api/v2/report/{reportId}/download', {
    params: { reportId },
  });
  saveBlob(blob, name);
}

/**
 * POST /api/v2/report/test — renders the template now and returns the document.
 * The body needs the id as an entity id object; a bare string fails deserialisation.
 */
export async function renderReportBlob(templateId: string): Promise<Blob> {
  return apiDownload('post', '/api/v2/report/test', {
    body: {
      reportTemplateId: { entityType: 'REPORT_TEMPLATE', id: templateId },
      timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
    } as never,
  });
}

/** Renders the template and saves the document to the user's downloads. */
export async function renderReportPreview(templateId: string, name: string) {
  saveBlob(await renderReportBlob(templateId), name);
}

/**
 * POST /api/v2/report — renders the template and stores the document, so it shows
 * up in the list below and can be downloaded or deleted like any stored report.
 * The `info` part carries the entity fields only; the server fills the tenant and
 * the author from the session.
 */
export async function storeReport(
  templateId: string,
  name: string,
  format: string,
) {
  const blob = await renderReportBlob(templateId);
  return apiMultipart('post', '/api/v2/report', {
    fields: {
      info: JSON.stringify({
        format,
        name,
        templateId: { entityType: 'REPORT_TEMPLATE', id: templateId },
      }),
      file: blob,
    },
  });
}

function saveBlob(blob: Blob, name: string) {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = name;
  anchor.click();
  URL.revokeObjectURL(url);
}

/** DELETE /api/v2/report/{reportId} */
export function deleteReport(reportId: string) {
  return apiCall('delete', '/api/v2/report/{reportId}', {
    params: { reportId },
  });
}
