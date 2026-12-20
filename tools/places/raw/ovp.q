[out:csv(::type,::id,::lat,::lon,place,name,"name:fa","name:en",population,ele;true;"\t")][timeout:900];
area["ISO3166-1"="IR"][admin_level=2]->.a;
(node(area.a)[place~"^(city|town|village|hamlet|suburb|neighbourhood|isolated_dwelling|locality)$"];);
out;
