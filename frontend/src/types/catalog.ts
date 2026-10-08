export type Category={id:string;name:string;slug:string;description?:string;imageUrl?:string;sortOrder:number;active:boolean;parentId?:string}
export type Brand={id:string;name:string;slug:string;description?:string;logoUrl?:string;active:boolean}
export type Tag={id:string;name:string;slug:string}
export type ProductImage={id:string;imageUrl:string;sortOrder:number;primary:boolean}
export type Variant={id:string;sku:string;size?:string;color?:string;colorHex?:string;price:number;originalPrice?:number;imageUrl?:string;active:boolean}
export type Product={id:string;name:string;slug:string;description?:string;status:'ACTIVE'|'INACTIVE'|'DRAFT'|'DISCONTINUED';gender?:'MALE'|'FEMALE'|'UNISEX';style?:string;material?:string;basePrice:number;avgRating:number;reviewCount:number;totalSold:number;createdAt:string;category:Category;brand:Brand;variants:Variant[];images:ProductImage[];tags:Tag[]}
export type Page<T>={content:T[];page:number;size:number;totalElements:number;totalPages:number;last:boolean}
