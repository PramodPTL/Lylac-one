import { UserService } from './user.service';

describe('UserService', () => {
  it('lists the users of the store that is asked for', () => {
    const crud = jasmine.createSpyObj('CrudService', ['get']);
    const users = new UserService(crud);
    users.getUsersList('CITY', { count: 20 });
    expect(crud.get).toHaveBeenCalledWith('/v1/private/users', { count: 20, store: 'CITY' });
    users.getUsersList(undefined, { count: 20 });
    expect(crud.get).toHaveBeenCalledWith('/v1/private/users', { count: 20 });
  });
});
