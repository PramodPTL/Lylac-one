/**
 * @license
 */
// The file contents for the current environment will overwrite these during build.
// The build system defaults to the dev environment which uses `environment.ts`, but if you do
// `ng build --env=prod` then `environment.prod.ts` will be used instead.
// The list of which env maps to which file can be found in `.angular-cli.json`.

//mode MARKETPLACE Category and options are global
//mode STORE Category and options are specific


export const environment = {
    production: false,
    //GOOGLE MAP
    googleApiKey: '',
    //MARKETPLACE | BTB | STANDARD
    mode: 'STANDARD',
    //API URL
    //apiUrl: "http://localhost:8080/api/api",
    apiUrl: 'http://localhost:8080/api',
    // the customer storefront, for the home page editor's preview links (storefront plan R1)
    storefrontUrl: 'http://localhost:3000',
    shippingApi: 'http://localhost:9090/shipping/api/v1',
    client: {
        language: {
            default: 'en',
            // the languages of the admin's own screens: one file each in assets/i18n
            array: ['en', 'hi', 'gu', 'kn', 'pa'],
            // the languages of the shops' texts, which the API must know (its LANGUAGE table)
            texts: ['en'],
        },
    },
};
