// Angular HTTP client and interceptors: provideHttpClient.
import { provideHttpClient } from '@angular/common/http';
// Angular fake HTTP backend for tests: HttpTestingController, provideHttpClientTesting.
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Our own code from ./comment-api: CommentApi.
import { CommentApi } from './comment-api';
// Our own code from ./history-api: HistoryApi.
import { HistoryApi } from './history-api';
// Our own code from ./models: CreateTaskRequest.
import { CreateTaskRequest } from './models';
// Our own code from ./task-api: TaskApi.
import { TaskApi } from './task-api';
// Our own code from ./user-api: UserApi.
import { UserApi } from './user-api';

describe('API clients', () => {
  // The test "server": it lets the test see each request and decide the answer.
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  // Fails if a request was sent that the test did not expect or answer.
  afterEach(() => controller.verify());

  // A sample task body used by the create/update tests.
  const body: CreateTaskRequest = {
    title: 'Prepare deck',
    description: null,
    priority: 'HIGH',
    dueDate: '2026-12-20',
    assigneeId: 'b0b00000-0000-4000-8000-000000000002',
  };

  describe('TaskApi', () => {
    let api: TaskApi;
    beforeEach(() => (api = TestBed.inject(TaskApi)));

    it('lists tasks without query parameters by default', () => {
      // subscribe() starts the request; expectOne asserts exactly one matching request was made.
      api.list().subscribe();
      const request = controller.expectOne('/api/tasks');
      expect(request.request.method).toBe('GET');
      expect(request.request.params.keys()).toEqual([]);
      // flush() answers it with an empty list.
      request.flush([]);
    });

    it('sends status and assigneeId filters as query parameters', () => {
      api.list({ status: 'BLOCKED', assigneeId: 'u-1' }).subscribe();
      const request = controller.expectOne('/api/tasks?status=BLOCKED&assigneeId=u-1');
      expect(request.request.params.get('status')).toBe('BLOCKED');
      expect(request.request.params.get('assigneeId')).toBe('u-1');
      request.flush([]);
    });

    it('omits empty filters', () => {
      // Null and empty filters must not appear in the URL at all.
      api.list({ status: null, assigneeId: '' }).subscribe();
      controller.expectOne('/api/tasks').flush([]);
    });

    it('gets, creates, updates, deletes and changes status with the contract URLs and bodies', () => {
      // Each call must use the right HTTP method, URL and body (the API contract).
      api.get(42).subscribe();
      const get = controller.expectOne('/api/tasks/42');
      expect(get.request.method).toBe('GET');
      get.flush({});

      api.create(body).subscribe();
      const create = controller.expectOne('/api/tasks');
      expect(create.request.method).toBe('POST');
      expect(create.request.body).toEqual(body);
      create.flush({});

      api.update(42, { ...body, version: 3 }).subscribe();
      const update = controller.expectOne('/api/tasks/42');
      expect(update.request.method).toBe('PUT');
      expect(update.request.body).toEqual({ ...body, version: 3 });
      update.flush({});

      api.delete(42).subscribe();
      const remove = controller.expectOne('/api/tasks/42');
      expect(remove.request.method).toBe('DELETE');
      // 204 No Content: success without a body.
      remove.flush(null, { status: 204, statusText: 'No Content' });

      api.changeStatus(42, 'IN_PROGRESS', 7).subscribe();
      const patch = controller.expectOne('/api/tasks/42/status');
      expect(patch.request.method).toBe('PATCH');
      // The version travels with the status change (optimistic locking).
      expect(patch.request.body).toEqual({ status: 'IN_PROGRESS', version: 7 });
      patch.flush({});
    });
  });

  it('UserApi calls /api/me and /api/users/assignees', () => {
    const api = TestBed.inject(UserApi);
    api.me().subscribe();
    controller.expectOne({ method: 'GET', url: '/api/me' }).flush({});
    api.assignees().subscribe();
    controller.expectOne({ method: 'GET', url: '/api/users/assignees' }).flush([]);
  });

  it('HistoryApi reads the task history', () => {
    TestBed.inject(HistoryApi).list(7).subscribe();
    controller.expectOne({ method: 'GET', url: '/api/tasks/7/history' }).flush([]);
  });

  it('CommentApi lists and adds comments', () => {
    const api = TestBed.inject(CommentApi);
    api.list(7).subscribe();
    controller.expectOne({ method: 'GET', url: '/api/tasks/7/comments' }).flush([]);

    api.add(7, 'Waiting for the logo files.').subscribe();
    const post = controller.expectOne({ method: 'POST', url: '/api/tasks/7/comments' });
    expect(post.request.body).toEqual({ body: 'Waiting for the logo files.' });
    post.flush({});
  });
});
