#!/usr/bin/env python3
import urllib.request, urllib.parse, json

CLIENT_ID = "96dHZVzsAuvjqBKkIzcwXyUcoC8M6KrIWXzU6LcAkz-sSeDLur_KJMAaRLb_sTk8ze7-HJS3q-h7CTXCEJgjqw=="
CLIENT_SECRET = "lrFxI-iSEg9wpV44679azT44C7hYAAYnBwznQuKODFx4EWqy3lkebQAMCbXLKtSfdBEFoUtrtq_JDau0spItncGc1Ps9IJIs"
API_KEY = "80cb9f26ce1ed177736b033cd04ee518"

data = urllib.parse.urlencode({"grant_type":"client_credentials","client_id":CLIENT_ID,"client_secret":CLIENT_SECRET}).encode()
token = json.loads(urllib.request.urlopen(urllib.request.Request("https://outpost.mappls.com/api/security/oauth/token", data=data)).read())["access_token"]
print(f"Token: {token[:20]}...")
headers = {"Authorization": f"Bearer {token}"}

def get(url, hdrs=None):
    req = urllib.request.Request(url, headers=(hdrs or headers))
    try:
        resp = urllib.request.urlopen(req, timeout=8)
        return resp.status, resp.read().decode()
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()

# Test 1: legacy route_adv with eLoc codes (some Mappls endpoints support this)
print("\n=== Legacy route_adv with eLocs ===")
code, body = get(f"https://apis.mapmyindia.com/advancedmaps/v1/{API_KEY}/route_adv/driving/MMI000;1T182A?steps=true&geometries=polyline")
print(f"HTTP {code}: {body[:500]}")

# Test 2: legacy geocode API with API key for eLoc
print("\n=== Legacy geocode with eLoc ===")
code, body = get(f"https://apis.mapmyindia.com/advancedmaps/v1/{API_KEY}/geo_code?addr=1T182A&region=IND&rtype=1", hdrs={})
print(f"HTTP {code}: {body[:500]}")

# Test 3: Mappls PIN API (resolves elocs directly)
print("\n=== Mappls REST pin lookup ===")
code, body = get(f"https://apis.mapmyindia.com/advancedmaps/v1/{API_KEY}/mmi_pin/1T182A", hdrs={})
print(f"HTTP {code}: {body[:500]}")

# Test 4: Atlas directions with eLoc fallback
print("\n=== Atlas directions with eLoc ===")
code, body = get(f"https://atlas.mappls.com/api/directions/v1/driving/MMI000;1T182A?steps=true&overview=full&geometries=polyline")
print(f"HTTP {code}: {body[:500]}")

# Test 5: Nearby API matching the exact eLoc
print("\n=== Nearby search matching eLoc ===")
code, body = get(f"https://atlas.mappls.com/api/places/nearby/json?keywords=HISMON&refLocation=28.6139,77.209&radius=100&sortBy=dist&page=1")
data2 = json.loads(body) if code == 200 else {}
locs = data2.get("suggestedLocations", [])
for l in locs[:3]:
    print(f"  {l.get('placeName')} | eLoc={l.get('eLoc')} | lat={l.get('latitude')} | lng={l.get('longitude')}")
