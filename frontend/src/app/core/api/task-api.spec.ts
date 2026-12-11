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

// Test group: API clients.
describe('API clients', () => {
  // The test "server": it lets the test see each request and decide the answer.
  let controller: HttpTestingController;

  // Runs before every test in this group.
  beforeEach(() => {
    // Call configureTestingModule on TestBed.
    TestBed.configureTestingModule({
      // Services this test or component provides.
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  // Fails if a request was sent that the test did not expect or answer.
  afterEach(() => controller.verify());

  // A sample task body used by the create/update tests.
  const body: CreateTaskRequest = {
    // Property title: 'Prepare deck'.
    title: 'Prepare deck',
    description: null,
    priority: 'HIGH',
    dueDate: '2026-12-20',
    assigneeId: 'b0b00000-0000-4000-8000-000000000002',
  };

  describe('TaskApi', () => {
    // Variable api (TaskApi), filled in before each test.
    let api: TaskApi;
    // Runs before every test in this group.
    beforeEach(() => (api = TestBed.inject(TaskApi)));

    // Test: lists tasks without query parameters by default.
    it('lists tasks without query parameters by default', () => {
      // subscribe() starts the request; expectOne asserts exactly one matching request was made.
      api.list().subscribe();
      // Local value request: controller.expectOne('/api/tasks')
      const request = controller.expectOne('/api/tasks');
      // Checks that request.request.method is 'GET'.
      expect(request.request.method).toBe('GET');
      // Checks that request.request.params.keys() equals [].
      expect(request.request.params.keys()).toEqual([]);
      // flush() answers it with an empty list.
      request.flush([]);
    });

    // Test: sends status and assigneeId filters as query parameters.
    it('sends status and assigneeId filters as query parameters', () => {
      // Call list on api.
      api.list({ status: 'BLOCKED', assigneeId: 'u-1' }).subscribe();
      // Local value request: controller.expectOne('/api/tasks?status=BLOCKED&assigneeId=...
      const request = controller.expectOne('/api/tasks?status=BLOCKED&assigneeId=u-1');
      // Checks that request.request.params.get('status') is 'BLOCKED'.
      expect(request.request.params.get('status')).toBe('BLOCKED');
      // Checks that request.request.params.get('assigneeId') is 'u-1'.
      expect(request.request.params.get('assigneeId')).toBe('u-1');
      // Answer the pending request with this body.
      request.flush([]);
    });

    // Test: omits empty filters.
    it('omits empty filters', () => {
      // Null and empty filters must not appear in the URL at all.
      api.list({ status: null, assigneeId: '' }).subscribe();
      // Expect exactly one HTTP request to '/api/tasks'.
      controller.expectOne('/api/tasks').flush([]);
    });

    // Test: gets, creates, updates, deletes and changes status with the contract URLs and bodies.
    it('gets, creates, updates, deletes and changes status with the contract URLs and bodies', () => {
      // Each call must use the right HTTP method, URL and body (the API contract).
      api.get(42).subscribe();
      // Local value get: controller.expectOne('/api/tasks/42')
      const get = controller.expectOne('/api/tasks/42');
      // Checks that get.request.method is 'GET'.
      expect(get.request.method).toBe('GET');
      // Answer the pending request with this body.
      get.flush({});

      // Call create on api.
      api.create(body).subscribe();
      // Local value create: controller.expectOne('/api/tasks')
      const create = controller.expectOne('/api/tasks');
      // Checks that create.request.method is 'POST'.
      expect(create.request.method).toBe('POST');
      // Checks that create.request.body equals body.
      expect(create.request.body).toEqual(body);
      // Answer the pending request with this body.
      create.flush({});

      // Call update on api.
      api.update(42, { ...body, version: 3 }).subscribe();
      // Local value update: controller.expectOne('/api/tasks/42')
      const update = controller.expectOne('/api/tasks/42');
      // Checks that update.request.method is 'PUT'.
      expect(update.request.method).toBe('PUT');
      // Checks that update.request.body equals { ...body, version: 3 }.
      expect(update.request.body).toEqual({ ...body, version: 3 });
      // Answer the pending request with this body.
      update.flush({});

      // Call delete on api.
      api.delete(42).subscribe();
      // Local value remove: controller.expectOne('/api/tasks/42')
      const remove = controller.expectOne('/api/tasks/42');
      // Checks that remove.request.method is 'DELETE'.
      expect(remove.request.method).toBe('DELETE');
      // 204 No Content: success without a body.
      remove.flush(null, { status: 204, statusText: 'No Content' });

      // Call changeStatus on api.
      api.changeStatus(42, 'IN_PROGRESS', 7).subscribe();
      // Local value patch: controller.expectOne('/api/tasks/42/status')
      const patch = controller.expectOne('/api/tasks/42/status');
      // Checks that patch.request.method is 'PATCH'.
      expect(patch.request.method).toBe('PATCH');
      // The version travels with the status change (optimistic locking).
      expect(patch.request.body).toEqual({ status: 'IN_PROGRESS', version: 7 });
      // Answer the pending request with this body.
      patch.flush({});
    });
  });

  // Test: UserApi calls /api/me and /api/users/assignees.
  it('UserApi calls /api/me and /api/users/assignees', () => {
    // Local value api: TestBed.inject(UserApi)
    const api = TestBed.inject(UserApi);
    // Call me on api.
    api.me().subscribe();
    // Expect exactly one HTTP request to { method: 'GET', url: '/api/me' }.
    controller.expectOne({ method: 'GET', url: '/api/me' }).flush({});
    // Call assignees on api.
    api.assignees().subscribe();
    // Expect exactly one HTTP request to { method: 'GET', url: '/api/users/assig....
    controller.expectOne({ method: 'GET', url: '/api/users/assignees' }).flush([]);
  });

  // Test: HistoryApi reads the task history.
  it('HistoryApi reads the task history', () => {
    // Call inject on TestBed.
    TestBed.inject(HistoryApi).list(7).subscribe();
    // Expect exactly one HTTP request to { method: 'GET', url: '/api/tasks/7/his....
    controller.expectOne({ method: 'GET', url: '/api/tasks/7/history' }).flush([]);
  });

  // Test: CommentApi lists and adds comments.
  it('CommentApi lists and adds comments', () => {
    // Local value api: TestBed.inject(CommentApi)
    const api = TestBed.inject(CommentApi);
    // Call list on api.
    api.list(7).subscribe();
    // Expect exactly one HTTP request to { method: 'GET', url: '/api/tasks/7/com....
    controller.expectOne({ method: 'GET', url: '/api/tasks/7/comments' }).flush([]);

    // Call add on api.
    api.add(7, 'Waiting for the logo files.').subscribe();
    // Local value post: controller.expectOne({ method: 'POST', url: '/api/tasks/7/c...
    const post = controller.expectOne({ method: 'POST', url: '/api/tasks/7/comments' });
    // Checks that post.request.body equals { body: 'Waiting for the logo files.' }.
    expect(post.request.body).toEqual({ body: 'Waiting for the logo files.' });
    // Answer the pending request with this body.
    post.flush({});
  });
});
