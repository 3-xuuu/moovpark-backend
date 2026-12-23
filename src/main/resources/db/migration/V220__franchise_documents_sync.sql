-- Đồng bộ Portal với bộ tài liệu nhượng quyền 12/2026.
-- center_model: mô hình ghi vào hợp đồng (RESORT | STANDARD | FLAGSHIP), quyết định phí cấp phép.
ALTER TABLE investments ADD COLUMN center_model VARCHAR(16);

-- Bộ giả định ROI v2: giá trị mặc định tái tạo số của hồ sơ từng mô hình (quy đổi 25.000 đồng/USD).
-- Standard: hồ sơ 200 m² đất; Flagship: Outdoor Village 1.000 m²; Resort: 100 m² trong quán café 200 m².
-- approved_* để trống: kế toán phải duyệt như bản v1.
INSERT INTO portal_roi_assumption_sets(product_line, model_key, country, currency, version, config_json)
VALUES
('MOOVPARK_LICENSING', 'STANDARD', '*', 'USD', 2,
 '{"exchangeRate":1,"royaltyRate":0.05,"saasFeeAnnual":1200,"marketingRate":0.025,"defaultWorkingCapital":0,"licensingFee":10000,"setupFee":0,"depositMonths":3,"fitoutPerSqm":426,"utilitiesPerSqm":1.47,"cogsFnbRate":0.43,"defaultArea":300,"defaultRent":6,"defaultAvgTicket":6,"defaultDailyVisitors":25,"defaultFnbConversionPct":80,"defaultAvgFnbSpend":5,"defaultPayroll":4800,"defaultClassesRevenue":8100}'),
('MOOVPARK_LICENSING', 'FLAGSHIP', '*', 'USD', 2,
 '{"exchangeRate":1,"royaltyRate":0.05,"saasFeeAnnual":1200,"marketingRate":0.025,"defaultWorkingCapital":0,"licensingFee":10000,"setupFee":1200,"depositMonths":0,"fitoutPerSqm":129.2,"utilitiesPerSqm":1.1,"cogsFnbRate":0.527,"defaultArea":1000,"defaultRent":0,"defaultAvgTicket":13,"defaultDailyVisitors":40,"defaultFnbConversionPct":55,"defaultAvgFnbSpend":6.7,"defaultPayroll":5920,"defaultClassesRevenue":2400}'),
('MOOVPARK_LICENSING', 'RESORT', '*', 'USD', 2,
 '{"exchangeRate":1,"royaltyRate":0.05,"saasFeeAnnual":1200,"marketingRate":0.025,"defaultWorkingCapital":0,"licensingFee":5000,"setupFee":0,"depositMonths":0,"fitoutPerSqm":207,"utilitiesPerSqm":2.5,"cogsFnbRate":0.383,"defaultArea":100,"defaultRent":0,"defaultAvgTicket":5.7,"defaultDailyVisitors":20,"defaultFnbConversionPct":80,"defaultAvgFnbSpend":5,"defaultPayroll":2200,"defaultClassesRevenue":4200}')
ON CONFLICT (product_line, model_key, country, version) DO NOTHING;
