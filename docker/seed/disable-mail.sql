-- Apply only to a freshly restored disposable copy, before starting the web app.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
UPDATE dbo.ScheduleTask SET Enabled = 0 WHERE Type LIKE '%QueuedMessagesSendTask%';
IF @@ROWCOUNT = 0 THROW 50001, 'Unknown mail scheduler. Check the QA seed version.', 1;
UPDATE dbo.EmailAccount SET Host = '127.0.0.1', Port = 1, Username = '', Password = '', EnableSsl = 0;
IF EXISTS (SELECT 1 FROM dbo.ScheduleTask WHERE Type LIKE '%QueuedMessagesSendTask%' AND Enabled = 1)
   OR EXISTS (SELECT 1 FROM dbo.EmailAccount WHERE Host <> '127.0.0.1' OR Port <> 1 OR NULLIF(Password, '') IS NOT NULL)
    THROW 50002, 'Could not isolate QA mail.', 1;
COMMIT TRANSACTION;
