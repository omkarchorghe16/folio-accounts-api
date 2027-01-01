-- The icons beside a stock, an ETF or a mutual fund that open another website: a switch for each icon and role, not a page.
-- The key is link-<group>-<website>, as the web app spells it (src/app/shared/utils/research-links.ts). All are on in the web
-- app (no row means on). The iOS app has no switches for them yet and shows its own links; there is no Android app, so off there.
insert into feature_flags (feature_key, label, sort_order) values
    ('link-us-yahoo-finance', 'Link, US stocks and ETFs: Yahoo Finance', 200),
    ('link-us-tradingview', 'Link, US stocks and ETFs: TradingView', 201),
    ('link-us-finviz', 'Link, US stocks and ETFs: Finviz', 202),
    ('link-us-google-finance', 'Link, US stocks and ETFs: Google Finance', 203),
    ('link-us-google-images', 'Link, US stocks and ETFs: Google image search', 204),
    ('link-india-stock-tradingview', 'Link, India stocks: TradingView', 210),
    ('link-india-stock-screener', 'Link, India stocks: Screener', 211),
    ('link-india-stock-finology', 'Link, India stocks: Finology', 212),
    ('link-india-stock-google-images', 'Link, India stocks: Google image search', 213),
    ('link-india-etf-tradingview', 'Link, India ETFs: TradingView', 220),
    ('link-india-etf-screener', 'Link, India ETFs: Screener', 221),
    ('link-india-etf-etf-screen', 'Link, India ETFs: ETF Screen', 222),
    ('link-india-etf-zerodha', 'Link, India ETFs: Zerodha', 223),
    ('link-india-etf-google-images', 'Link, India ETFs: Google image search', 224),
    ('link-fund-groww', 'Link, mutual funds: Groww', 230),
    ('link-fund-zerodha', 'Link, mutual funds: Zerodha Coin', 231),
    ('link-fund-5paisa', 'Link, mutual funds: 5paisa', 232),
    ('link-fund-cleartax', 'Link, mutual funds: ClearTax', 233);

insert into mobile_feature_access (platform, feature_key, is_enabled)
    select 'ANDROID', feature_key, false from feature_flags where feature_key like 'link-%';
