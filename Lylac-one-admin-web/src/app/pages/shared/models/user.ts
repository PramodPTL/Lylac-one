export class User {
  id!: number;
  active!: boolean;
  defaultLanguage!: string;
  emailAddress!: string;
  firstName!: string;
  groups!: { id: number; name: string }[];
  lastAccess!: string;
  lastName!: string;
  loginTime!: string;
  merchant!: string;
  permissions!:	[];
  userName!: string;
}
