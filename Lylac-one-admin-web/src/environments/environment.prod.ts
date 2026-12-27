/**
 * @license
 */
export const environment = {
    production: true,
    //GOOGLE MAP
    googleApiKey: window['env']['APP_MAP_API_KEY'] || '',
    //MARKETPLACE | BTB | STANDARD
    mode: 'STANDARD',
    //API URL
    apiUrl: window['env']['APP_BASE_URL'] || 'http://localhost:8080/api',
    // the customer storefront, for the home page editor's preview links (storefront plan R1)
    storefrontUrl: window['env']['APP_STOREFRONT_URL'] || '',
    shippingApi: window['env']['APP_SHIPPING_URL'] || 'http://localhost:9090/api',
    client: {
        language: {
            default: window['env']['APP_DEFAULT_LANGUAGE'] || 'en',
            // the languages of the admin's own screens: one file each in assets/i18n
            array: ['en', 'hi', 'gu', 'kn', 'pa'],
            // the languages of the shops' texts, which the API must know (its LANGUAGE table)
            texts: ['en'],
        },
    },
};
