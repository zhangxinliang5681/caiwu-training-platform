-- S2 教师人工复核改分：在自动判分结果上叠加人工分（保留自动分作可追溯）。
-- 生效分 = reviewed_score 有则取之，否则取 score(自动分)。
ALTER TABLE grading_result
  ADD COLUMN reviewed_score  INT          NULL COMMENT '人工复核分(空=未复核,按自动分)' AFTER earned_weight,
  ADD COLUMN reviewer_id     BIGINT       NULL COMMENT '复核教师 id'                  AFTER reviewed_score,
  ADD COLUMN review_comment  VARCHAR(255) NULL COMMENT '复核意见'                      AFTER reviewer_id,
  ADD COLUMN reviewed_at     DATETIME(3)  NULL                                         AFTER review_comment;
