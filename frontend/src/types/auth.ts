export type Role = 'STAFF' | 'MANAGER';

export interface LoginRequest {
  userName: string;
  password: string;
}

export interface UserInfo {
  userId: number;
  userName: string;
  fullname: string;
  role: Role;
  departmentId: number;
  departmentName: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: 'Bearer';
  user: UserInfo;
}
