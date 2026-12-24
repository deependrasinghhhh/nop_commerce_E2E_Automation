-- The v5 image no longer bundles Payments.Manual. Keep the selection step
-- visible even when Check / Money Order is the only available provider.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
UPDATE dbo.Setting SET Value = 'False'
WHERE Name = 'paymentsettings.bypasspaymentmethodselectionifonlyone';
IF @@ROWCOUNT = 0 THROW 50003, 'Missing payment selection setting in QA seed.', 1;
UPDATE dbo.Setting SET Value = 'Payments.CheckMoneyOrder'
WHERE Name = 'paymentsettings.activepaymentmethodsystemnames';
IF @@ROWCOUNT = 0 THROW 50004, 'Missing active payment methods in QA seed.', 1;
COMMIT TRANSACTION;
