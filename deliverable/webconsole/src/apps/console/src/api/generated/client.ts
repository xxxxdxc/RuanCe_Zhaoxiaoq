/**
 * Typed runtime for the declarations in `./paths`.
 *
 * The declarations are generated from the server's OpenAPI document
 * (`script/gen/openapi-client.py`), so a path that the server no longer serves —
 * or a query field the server renamed — fails to compile instead of failing in
 * the browser weeks later.
 *
 * The transport is deliberately the existing `requestClient`: authentication,
 * the `/api` base URL, error reporting and token refresh stay in one place.
 */
import type { OpenApiMethod, OpenApiPath, OpenApiPaths } from './paths';

import { requestClient } from '#/api/request';

/** The base URL `requestClient` already prefixes, which the spec includes. */
const API_PREFIX = '/api';

export type Operation<
  P extends OpenApiPath,
  M extends OpenApiMethod,
> = M extends keyof OpenApiPaths[P] ? OpenApiPaths[P][M] : never;

export type OperationResponse<O> = O extends { response: infer R } ? R : void;

type RequiredBody<O> = O extends { body: infer R } ? R : never;
type OptionalBody<O> = O extends { body?: infer R } ? R : never;
type PathParams<O> = O extends { params: infer R }
  ? R
  : Record<string, number | string>;
type QueryParams<O> = O extends { query?: infer R }
  ? R
  : Record<string, unknown>;

/**
 * Query values keep their field names but lose the literal unions: shared types
 * such as `PageLink` carry `sortProperty` as a plain string, and one type cannot
 * narrow per endpoint. Renaming a query field still fails to compile, which is
 * the check that matters.
 */
type Widen<T> = T extends (infer U)[]
  ? Widen<U>[]
  : T extends string
    ? string
    : T;
type QueryArgs<O> = {
  [K in keyof NonNullable<QueryParams<O>>]?: Widen<
    NonNullable<QueryParams<O>>[K]
  >;
};

/**
 * Arguments of one call: `params` fills `{placeholders}`, `query` becomes the
 * query string, `body` the JSON payload (required exactly when the spec marks the
 * request body required).
 */
export type CallArgs<O> = {
  params?: PathParams<O>;
  query?: QueryArgs<O>;
  /**
   * Extra request headers. Authentication and locale are added by the request
   * interceptors and must not be repeated here; this exists for endpoints that
   * declare a header parameter of their own.
   */
  headers?: Record<string, string>;
  /**
   * Query serialiser override. Telemetry endpoints repeat `key` and expect
   * `key=a&key=b`, which needs `{ indexes: null }`.
   */
  paramsSerializer?:
    | ((params: Record<string, unknown>) => string)
    | { indexes?: null | boolean };
  signal?: AbortSignal;
  skipErrorHandler?: boolean;
  /** Per-operation timeout, e.g. long-running simulation kernel startup. */
  timeout?: number;
} & ([RequiredBody<O>] extends [never]
  ? { body?: OptionalBody<O> }
  : { body: RequiredBody<O> });

/**
 * `/api/v2/report/{id}` plus `{ id: 'x' }` becomes `/v2/report/x`, because the
 * request client already appends `/api`.
 */
export function buildUrl(
  path: string,
  params?: Record<string, unknown>,
): string {
  const filled = path.replaceAll(/\{([^}]+)\}/g, (_whole, name: string) => {
    const value = params?.[name];
    if (value === undefined || value === null) {
      throw new Error(`missing path parameter "${name}" in ${path}`);
    }
    return encodeURIComponent(String(value));
  });
  return filled.startsWith(`${API_PREFIX}/`)
    ? filled.slice(API_PREFIX.length)
    : filled;
}

/** One typed request. `body` is only sent for methods that accept one. */
export async function apiCall<P extends OpenApiPath, M extends OpenApiMethod>(
  method: M,
  path: P,
  args?: CallArgs<Operation<P, M>>,
): Promise<OperationResponse<Operation<P, M>>> {
  const {
    body,
    headers,
    params,
    paramsSerializer,
    query,
    signal,
    skipErrorHandler,
    timeout,
  } = (args ?? {}) as {
    body?: unknown;
    headers?: Record<string, string>;
    params?: Record<string, unknown>;
    paramsSerializer?:
      | ((params: Record<string, unknown>) => string)
      | { indexes?: null | boolean };
    query?: Record<string, unknown>;
    signal?: AbortSignal;
    skipErrorHandler?: boolean;
    timeout?: number;
  };
  const data = await requestClient.request(buildUrl(String(path), params), {
    data: body,
    headers,
    method: method.toUpperCase(),
    params: query,
    paramsSerializer,
    signal,
    skipErrorHandler,
    timeout,
  });
  return data as OperationResponse<Operation<P, M>>;
}

/**
 * A call whose body is `multipart/form-data`, which is what the document
 * declares for every upload. The fields are named as the form expects them, and
 * the content type is left to the browser so that it can add the boundary.
 */
export async function apiMultipart<
  P extends OpenApiPath,
  M extends OpenApiMethod,
>(
  method: M,
  path: P,
  args: Omit<CallArgs<Operation<P, M>>, 'body'> & {
    fields: Record<string, Blob | string | undefined>;
  },
): Promise<OperationResponse<Operation<P, M>>> {
  const { fields, headers, params, query, signal, skipErrorHandler } = args as {
    fields: Record<string, Blob | string | undefined>;
    headers?: Record<string, string>;
    params?: Record<string, unknown>;
    query?: Record<string, unknown>;
    signal?: AbortSignal;
    skipErrorHandler?: boolean;
  };
  const form = new FormData();
  for (const [name, value] of Object.entries(fields)) {
    if (value !== undefined) form.append(name, value);
  }
  const data = await requestClient.request(buildUrl(String(path), params), {
    data: form,
    headers,
    method: method.toUpperCase(),
    params: query,
    signal,
    skipErrorHandler,
  });
  return data as OperationResponse<Operation<P, M>>;
}

/**
 * A call that returns bytes. The spec marks these responses `format: binary`, and
 * they need `responseType: 'blob'`, which cannot be inferred at runtime.
 */
export async function apiDownload<
  P extends OpenApiPath,
  M extends OpenApiMethod,
>(method: M, path: P, args?: CallArgs<Operation<P, M>>): Promise<Blob> {
  const { body, headers, params, query, signal, skipErrorHandler } = (args ??
    {}) as {
    body?: unknown;
    headers?: Record<string, string>;
    params?: Record<string, unknown>;
    query?: Record<string, unknown>;
    signal?: AbortSignal;
    skipErrorHandler?: boolean;
  };
  const data = await requestClient.request(buildUrl(String(path), params), {
    data: body,
    headers,
    method: method.toUpperCase(),
    params: query,
    responseType: 'blob',
    signal,
    skipErrorHandler,
  });
  return data as Blob;
}
